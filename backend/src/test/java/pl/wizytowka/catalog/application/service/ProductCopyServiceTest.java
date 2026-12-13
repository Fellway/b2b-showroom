package pl.wizytowka.catalog.application.service;

import org.junit.jupiter.api.Test;
import pl.wizytowka.catalog.application.port.in.DraftProductCopyUseCase.DescribeCommand;
import pl.wizytowka.catalog.application.port.out.ProductCopywriter;
import pl.wizytowka.catalog.domain.Category;
import pl.wizytowka.catalog.domain.CategoryDetails;
import pl.wizytowka.catalog.domain.CategoryId;
import pl.wizytowka.catalog.domain.CategoryTranslation;
import pl.wizytowka.catalog.domain.ProductTranslation;
import pl.wizytowka.shared.domain.CatalogLanguage;
import pl.wizytowka.shared.domain.InvalidValueException;
import pl.wizytowka.shared.domain.Translations;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductCopyServiceTest {

    final InMemoryCatalogRepositories repositories = new InMemoryCatalogRepositories();
    final StubCopywriter copywriter = new StubCopywriter();
    final ProductCopyService service = new ProductCopyService(copywriter, repositories.categoryRepository);

    @Test
    void keepsPolishNameAndCareNoteWrittenByHuman() {
        copywriter.answer = Map.of(CatalogLanguage.PL, new ProductTranslation("Inna nazwa", "Opis.", "Inna uwaga"));

        var drafts = service.describe(new DescribeCommand("Sukienka Klara", null, "midi", "Prać na lewej stronie"));

        assertThat(drafts.get(CatalogLanguage.PL))
                .isEqualTo(new ProductTranslation("Sukienka Klara", "Opis.", "Prać na lewej stronie"));
    }

    @Test
    void passesPolishCategoryNameToCopywriter() {
        Category category = Category.create(new CategoryDetails(null, "sukienki", 0, true,
                Translations.ofDefault(new CategoryTranslation("Sukienki", null))));
        repositories.categories.put(category.id(), category);

        service.describe(new DescribeCommand("Klara", category.id(), "midi", null));
        assertThat(copywriter.brief.category()).isEqualTo("Sukienki");

        service.describe(new DescribeCommand("Klara", CategoryId.newId(), "midi", null));
        assertThat(copywriter.brief.category()).isNull();
    }

    @Test
    void replacesDashesButKeepsRangesAndHyphens() {
        copywriter.answer = Map.of(CatalogLanguage.EN,
                new ProductTranslation("Klara — midi dress", "A wrap dress – easy to wear, sizes 36–46, T-shirt fit.", null));

        assertThat(service.translate(ProductTranslation.named("Klara")).get(CatalogLanguage.EN)).isEqualTo(
                new ProductTranslation("Klara, midi dress", "A wrap dress, easy to wear, sizes 36–46, T-shirt fit.", null));
    }

    @Test
    void requiresKeywordsAndName() {
        assertThatThrownBy(() -> new DescribeCommand("Klara", null, " ", null)).isInstanceOf(InvalidValueException.class);
        assertThatThrownBy(() -> service.describe(new DescribeCommand(" ", null, "midi", null)))
                .isInstanceOf(InvalidValueException.class);
        assertThat(copywriter.brief).isNull();
    }

    static final class StubCopywriter implements ProductCopywriter {

        Map<CatalogLanguage, ProductTranslation> answer = Map.of();
        Brief brief;

        @Override
        public boolean isAvailable() {
            return true;
        }

        @Override
        public Map<CatalogLanguage, ProductTranslation> describe(Brief brief) {
            this.brief = brief;
            return answer;
        }

        @Override
        public Map<CatalogLanguage, ProductTranslation> translate(ProductTranslation polish) {
            return answer;
        }
    }
}
