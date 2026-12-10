package pl.wizytowka.catalog.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductSlugTest {

    @Test
    void buildsAddressFromPolishNameWithoutDiacritics() {
        assertThat(ProductSlug.fromName("Sukienka midi Kłara")).isEqualTo("sukienka-midi-klara");
        assertThat(ProductSlug.fromName("Żółta sukienka — ŁĄKA 2026!")).isEqualTo("zolta-sukienka-laka-2026");
        assertThat(ProductSlug.fromName("  Ćma  &  Źdźbło ")).isEqualTo("cma-zdzblo");
    }

    @Test
    void fallsBackWhenNameHasNoLettersAndTrimsLongNames() {
        assertThat(ProductSlug.fromName("„”…")).isEqualTo("model");
        String longName = "sukienka ".repeat(40);
        String slug = ProductSlug.fromName(longName);
        assertThat(slug).hasSizeLessThanOrEqualTo(ProductSlug.MAX_BASE_LENGTH).doesNotEndWith("-");
    }

    @Test
    void numbersRepeatedNamesFromTwo() {
        assertThat(ProductSlug.numbered("sukienka-klara", 2)).isEqualTo("sukienka-klara-2");
        assertThatThrownBy(() -> ProductSlug.numbered("sukienka-klara", 1)).isInstanceOf(IllegalArgumentException.class);
    }
}
