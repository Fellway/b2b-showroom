package pl.wizytowka.catalog.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SizeOrderTest {

    @Test
    void ordersNumbersThenLetterSizesThenOthersAlphabetically() {
        List<String> codes = List.of("XL", "ONE SIZE", "40", "S", "36,5", "M", "XXL", "34", "S/M", "XS", "L", "3XL", "38");

        assertThat(codes.stream().sorted(SizeOrder.BY_CODE).toList()).containsExactly(
                "34", "36,5", "38", "40", "XS", "S", "M", "L", "XL", "XXL", "3XL", "ONE SIZE", "S/M");
    }

    @Test
    void comparesNumbersByValueNotText() {
        assertThat(List.of("100", "98", "104").stream().sorted(SizeOrder.BY_CODE).toList())
                .containsExactly("98", "100", "104");
    }

    @Test
    void ignoresLetterCase() {
        assertThat(List.of("m", "xs", "L").stream().sorted(SizeOrder.BY_CODE).toList())
                .containsExactly("xs", "m", "L");
    }
}
