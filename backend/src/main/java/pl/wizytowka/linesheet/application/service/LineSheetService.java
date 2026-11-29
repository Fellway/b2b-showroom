package pl.wizytowka.linesheet.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.wizytowka.analytics.application.port.in.RecordAnalyticsEventsUseCase;
import pl.wizytowka.analytics.application.port.in.ServerEvent;
import pl.wizytowka.analytics.domain.AnalyticsEventType;
import pl.wizytowka.catalog.application.port.in.VariantSnapshotQuery;
import pl.wizytowka.catalog.application.view.SizeRun;
import pl.wizytowka.catalog.application.view.VariantSnapshot;
import pl.wizytowka.catalog.domain.ColorId;
import pl.wizytowka.catalog.domain.ProductId;
import pl.wizytowka.contact.application.port.in.SalesRepresentativeQuery;
import pl.wizytowka.contact.application.view.SalesRepresentativeContact;
import pl.wizytowka.identity.application.port.in.BuyerContactQuery;
import pl.wizytowka.identity.application.port.in.BuyerContactQuery.BuyerContact;
import pl.wizytowka.linesheet.application.port.in.CreateLineSheetCommand;
import pl.wizytowka.linesheet.application.port.in.CreateLineSheetUseCase;
import pl.wizytowka.linesheet.application.port.in.GetLineSheetPdfUseCase;
import pl.wizytowka.linesheet.application.port.out.LineSheetDocumentRenderer;
import pl.wizytowka.linesheet.application.port.out.LineSheetNumberGenerator;
import pl.wizytowka.linesheet.application.port.out.LineSheetRepository;
import pl.wizytowka.linesheet.application.view.CreatedLineSheet;
import pl.wizytowka.linesheet.application.view.LineSheetDocument;
import pl.wizytowka.linesheet.application.view.LineSheetPdf;
import pl.wizytowka.linesheet.domain.LineSheet;
import pl.wizytowka.linesheet.domain.LineSheetId;
import pl.wizytowka.linesheet.domain.Recipient;
import pl.wizytowka.linesheet.domain.SelectedVariant;
import pl.wizytowka.shared.application.port.out.FileStorage;
import pl.wizytowka.shared.application.port.out.TransactionalHooks;
import pl.wizytowka.shared.domain.BusinessRuleViolationException;
import pl.wizytowka.shared.domain.InvalidValueException;
import pl.wizytowka.shared.domain.ResourceNotFoundException;

import java.io.ByteArrayInputStream;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
class LineSheetService implements CreateLineSheetUseCase, GetLineSheetPdfUseCase {

    private static final String PDF_CONTENT_TYPE = "application/pdf";

    private final LineSheetRepository lineSheets;
    private final LineSheetNumberGenerator numbers;
    private final LineSheetDocumentRenderer renderer;
    private final VariantSnapshotQuery variantSnapshots;
    private final SalesRepresentativeQuery salesRepresentatives;
    private final BuyerContactQuery buyers;
    private final RecordAnalyticsEventsUseCase analytics;
    private final FileStorage fileStorage;
    private final TransactionalHooks transactionalHooks;
    private final Clock clock;

    LineSheetService(LineSheetRepository lineSheets, LineSheetNumberGenerator numbers, LineSheetDocumentRenderer renderer,
                     VariantSnapshotQuery variantSnapshots,
                     SalesRepresentativeQuery salesRepresentatives, BuyerContactQuery buyers,
                     RecordAnalyticsEventsUseCase analytics,
                     FileStorage fileStorage, TransactionalHooks transactionalHooks, Clock clock) {
        this.lineSheets = lineSheets;
        this.numbers = numbers;
        this.renderer = renderer;
        this.variantSnapshots = variantSnapshots;
        this.salesRepresentatives = salesRepresentatives;
        this.buyers = buyers;
        this.analytics = analytics;
        this.fileStorage = fileStorage;
        this.transactionalHooks = transactionalHooks;
        this.clock = clock;
    }

    @Override
    @Transactional
    public CreatedLineSheet create(CreateLineSheetCommand command) {
        // konto mogło zostać zawieszone w trakcie ważności access tokenu (do 15 min) — sprawdzamy stan w bazie
        BuyerContact buyer = buyers.activeBuyer(command.buyerAccountId())
                .orElseThrow(() -> new BusinessRuleViolationException("linesheet.buyer.not-active",
                        "Only an active buyer account can generate line sheets"));
        List<SelectedVariant> selections = resolveSelections(command);
        SalesRepresentativeContact salesRepresentative = resolveSalesRepresentative(command.salesRepresentativeId());
        Instant now = clock.instant();
        String referenceNumber = LineSheet.formatReference(now.atZone(ZoneOffset.UTC).getYear(), numbers.nextSequenceNumber());
        Recipient recipient = new Recipient(buyer.companyName(), buyer.contactName(), buyer.email(), buyer.phone(),
                buyer.taxId());

        // zgoda na przetwarzanie danych złożona przy rejestracji konta (D23)
        LineSheet sheet = LineSheet.create(referenceNumber, command.language(), recipient, command.message(), true,
                salesRepresentative == null ? null : salesRepresentative.id(), command.visitorId(), buyer.id(),
                selections, now);
        LineSheetDocument document = LineSheetDocuments.of(sheet, salesRepresentative);
        storePdf(sheet, document);
        sheet.attachPdf(LineSheetDocuments.storageKey(sheet), now);
        lineSheets.save(sheet);

        transactionalHooks.afterCommit(() -> analytics.recordServerEvent(new ServerEvent(
                AnalyticsEventType.LINE_SHEET_GENERATED, command.visitorId(), command.language(), null, null,
                sheet.id().value(), Map.of("items", String.valueOf(sheet.items().size())))));
        return new CreatedLineSheet(sheet.publicId(), sheet.referenceNumber());
    }

    @Override
    @Transactional(readOnly = true)
    public LineSheetPdf pdfForBuyer(UUID buyerAccountId, UUID publicId) {
        LineSheet sheet = lineSheets.findByPublicId(publicId)
                .filter(found -> found.isOwnedBy(buyerAccountId))
                .orElseThrow(LineSheetService::notFound);
        return pdf(sheet);
    }

    @Override
    @Transactional(readOnly = true)
    public LineSheetPdf pdfForStaff(LineSheetId id) {
        return pdf(lineSheets.findById(id).orElseThrow(LineSheetService::notFound));
    }

    private LineSheetPdf pdf(LineSheet sheet) {
        if (!sheet.hasPdf()) {
            throw pdfNotFound();
        }
        FileStorage.StoredFile file = fileStorage.open(sheet.pdfStorageKey()).orElseThrow(LineSheetService::pdfNotFound);
        return new LineSheetPdf(file.content(), file.sizeBytes(), sheet.referenceNumber() + ".pdf");
    }

    /** Rozwija pełne rozmiarówki (D28) na warianty: każdy aktywny rozmiar koloru w ilości = liczba paczek. */
    private List<SelectedVariant> resolveSelections(CreateLineSheetCommand command) {
        List<CreateLineSheetCommand.Selection> requested = command.selections();
        if (requested.isEmpty()) {
            throw new InvalidValueException("linesheet.items.empty", "Line sheet requires at least one item");
        }
        if (requested.size() > LineSheet.MAX_SIZE_RUNS) {
            throw new InvalidValueException("linesheet.items.too-many",
                    "Line sheet can contain at most " + LineSheet.MAX_SIZE_RUNS + " product colors");
        }
        Map<SizeRun.Key, Integer> packs = new LinkedHashMap<>();
        for (CreateLineSheetCommand.Selection selection : requested) {
            SizeRun.Key key = new SizeRun.Key(ProductId.of(selection.productId()), ColorId.of(selection.colorId()));
            if (packs.putIfAbsent(key, selection.packs()) != null) {
                throw new InvalidValueException("linesheet.items.duplicate", "Each product color can be selected only once");
            }
        }
        return variantSnapshots.sizeRuns(List.copyOf(packs.keySet()), command.language()).stream()
                .flatMap(run -> run.variants().stream().map(snapshot -> toSelection(snapshot, packs.get(run.key()))))
                .toList();
    }

    private static SelectedVariant toSelection(VariantSnapshot snapshot, Integer quantity) {
        return new SelectedVariant(snapshot.productId().value(), snapshot.variantId().value(), snapshot.styleCode(),
                snapshot.productName(), snapshot.colorName(), snapshot.sizeCode(), snapshot.sku().value(),
                snapshot.ean().value(), snapshot.pricing(), snapshot.imageStorageKey(), quantity);
    }

    private SalesRepresentativeContact resolveSalesRepresentative(UUID requestedId) {
        if (requestedId != null) {
            return salesRepresentatives.findActiveContact(requestedId)
                    .orElseThrow(() -> new InvalidValueException("linesheet.sales-representative.unknown",
                            "Selected sales representative is not available"));
        }
        return salesRepresentatives.activeRepresentatives().stream().findFirst().orElse(null);
    }

    /** Renderuje i zapisuje PDF; przy wycofaniu transakcji plik zostanie usunięty. */
    private void storePdf(LineSheet sheet, LineSheetDocument document) {
        byte[] pdf = renderer.render(document);
        String key = LineSheetDocuments.storageKey(sheet);
        fileStorage.store(key, new ByteArrayInputStream(pdf), pdf.length, PDF_CONTENT_TYPE);
        transactionalHooks.afterRollback(() -> fileStorage.delete(key));
    }

    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("linesheet.not-found", "Line sheet not found");
    }

    private static ResourceNotFoundException pdfNotFound() {
        return new ResourceNotFoundException("linesheet.pdf.not-found", "Line sheet PDF is not available");
    }
}
