package pl.wizytowka.catalog.adapter.in.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.wizytowka.catalog.adapter.in.web.dto.AdminProductResponses.TranslationResponse;
import pl.wizytowka.catalog.adapter.in.web.dto.LanguageMaps;
import pl.wizytowka.catalog.application.port.in.DraftProductCopyUseCase;
import pl.wizytowka.catalog.application.port.in.DraftProductCopyUseCase.DescribeCommand;
import pl.wizytowka.catalog.domain.CategoryId;
import pl.wizytowka.catalog.domain.ProductTranslation;
import pl.wizytowka.shared.domain.CatalogLanguage;

import java.util.Map;
import java.util.UUID;

/** Propozycje opisów i tłumaczeń modelu od AI (D39). Nic nie zapisuje, dlatego nie wymaga istniejącego modelu. */
@RestController
@RequestMapping("/api/v1/admin/product-copy")
class AdminProductCopyController {

    private final DraftProductCopyUseCase copy;

    AdminProductCopyController(DraftProductCopyUseCase copy) {
        this.copy = copy;
    }

    @GetMapping
    AvailabilityResponse availability() {
        return new AvailabilityResponse(copy.available());
    }

    @PostMapping("/describe")
    DraftResponse describe(@Valid @RequestBody DescribeRequest request) {
        CategoryId category = request.categoryId() == null ? null : CategoryId.of(request.categoryId());
        return DraftResponse.of(copy.describe(new DescribeCommand(request.name(), category, request.keywords(),
                request.careInstructions())));
    }

    @PostMapping("/translate")
    DraftResponse translate(@Valid @RequestBody TranslateRequest request) {
        return DraftResponse.of(copy.translate(new ProductTranslation(request.name(), request.description(),
                request.careInstructions())));
    }

    record DescribeRequest(@NotBlank @Size(max = 200) String name,
                           UUID categoryId,
                           @NotBlank @Size(max = 500) String keywords,
                           @Size(max = 2_000) String careInstructions) {
    }

    record TranslateRequest(@NotBlank @Size(max = 200) String name,
                            @Size(max = 10_000) String description,
                            @Size(max = 2_000) String careInstructions) {
    }

    record AvailabilityResponse(boolean available) {
    }

    record DraftResponse(Map<String, TranslationResponse> translations) {

        static DraftResponse of(Map<CatalogLanguage, ProductTranslation> drafts) {
            return new DraftResponse(LanguageMaps.toCodes(drafts, TranslationResponse::of));
        }
    }
}
