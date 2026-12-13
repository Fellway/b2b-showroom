package pl.wizytowka.catalog.application.service;

import org.springframework.stereotype.Service;
import pl.wizytowka.catalog.application.port.in.DraftProductCopyUseCase;
import pl.wizytowka.catalog.application.port.out.CategoryRepository;
import pl.wizytowka.catalog.application.port.out.ProductCopywriter;
import pl.wizytowka.catalog.domain.CategoryId;
import pl.wizytowka.catalog.domain.ProductTranslation;
import pl.wizytowka.shared.domain.CatalogLanguage;

import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Bez {@code @Transactional}: odpowiedź AI trwa kilkanaście sekund i nie może trzymać połączenia z bazą. */
@Service
class ProductCopyService implements DraftProductCopyUseCase {

    /** Myślnik w zdaniu; półpauza tylko ze spacjami, bo zakresy liczb („36–46”) zostają (D36). */
    private static final Pattern DASH = Pattern.compile("[ \\t\\u00A0]*—[ \\t\\u00A0]*|[ \\t\\u00A0]+–[ \\t\\u00A0]+");

    private final ProductCopywriter copywriter;
    private final CategoryRepository categories;

    ProductCopyService(ProductCopywriter copywriter, CategoryRepository categories) {
        this.copywriter = copywriter;
        this.categories = categories;
    }

    @Override
    public boolean available() {
        return copywriter.isAvailable();
    }

    @Override
    public Map<CatalogLanguage, ProductTranslation> describe(DescribeCommand command) {
        ProductTranslation polish = new ProductTranslation(command.name(), null, command.careInstructions());
        var brief = new ProductCopywriter.Brief(polish, categoryName(command.categoryId()), command.keywords());
        Map<CatalogLanguage, ProductTranslation> drafts = withoutDashes(copywriter.describe(brief));
        // nazwę i uwagę o pielęgnacji wpisał człowiek, AI pisze po polsku tylko opis
        drafts.computeIfPresent(CatalogLanguage.PL, (language, draft) ->
                new ProductTranslation(polish.name(), draft.description(), polish.careInstructions()));
        return drafts;
    }

    @Override
    public Map<CatalogLanguage, ProductTranslation> translate(ProductTranslation polish) {
        return withoutDashes(copywriter.translate(polish));
    }

    private String categoryName(CategoryId id) {
        if (id == null) {
            return null;
        }
        return categories.findById(id)
                .map(category -> category.details().translations().resolve(CatalogLanguage.PL).name())
                .orElse(null);
    }

    /** Model dostaje zakaz myślników w poleceniu; to zabezpieczenie na wypadek, gdyby go nie posłuchał (D36). */
    private static Map<CatalogLanguage, ProductTranslation> withoutDashes(Map<CatalogLanguage, ProductTranslation> drafts) {
        Map<CatalogLanguage, ProductTranslation> result = new EnumMap<>(CatalogLanguage.class);
        drafts.forEach((language, draft) -> result.put(language, new ProductTranslation(
                withoutDash(draft.name()), withoutDash(draft.description()), withoutDash(draft.careInstructions()))));
        return result;
    }

    private static String withoutDash(String text) {
        return text == null ? null : DASH.matcher(text).replaceAll(", ");
    }
}
