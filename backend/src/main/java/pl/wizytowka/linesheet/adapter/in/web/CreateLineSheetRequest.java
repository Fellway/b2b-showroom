package pl.wizytowka.linesheet.adapter.in.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import pl.wizytowka.linesheet.application.port.in.CreateLineSheetCommand;
import pl.wizytowka.linesheet.domain.LineSheet;
import pl.wizytowka.shared.domain.CatalogLanguage;

import java.util.List;
import java.util.UUID;

/**
 * Dane kontaktowe nie są przesyłane — PDF zawiera dane konta kupca (D23). Pozycje to pełne rozmiarówki (D28):
 * model × kolor × liczba paczek; backend sam rozwija je na wszystkie aktywne rozmiary.
 *
 * @param visitorId anonimowe id przeglądarki; frontend przekazuje je tylko po zgodzie na analitykę
 */
record CreateLineSheetRequest(@NotEmpty @Size(max = LineSheet.MAX_SIZE_RUNS) List<@Valid @NotNull Item> items,
                              @Size(max = 2000) String message,
                              UUID salesRepresentativeId,
                              UUID visitorId) {

    record Item(@NotNull UUID productId,
                @NotNull UUID colorId,
                @NotNull @Min(1) @Max(CreateLineSheetCommand.MAX_PACKS) Integer packs) {
    }

    CreateLineSheetCommand toCommand(UUID buyerAccountId, CatalogLanguage language) {
        return new CreateLineSheetCommand(buyerAccountId, language,
                items.stream().map(i -> new CreateLineSheetCommand.Selection(i.productId(), i.colorId(), i.packs())).toList(),
                message, salesRepresentativeId, visitorId);
    }
}
