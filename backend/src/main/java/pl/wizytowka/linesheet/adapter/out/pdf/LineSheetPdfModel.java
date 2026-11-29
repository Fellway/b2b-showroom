package pl.wizytowka.linesheet.adapter.out.pdf;

import java.util.List;

/**
 * Model szablonu PDF: wszystkie wartości są już sformatowane dla języka dokumentu (kwoty, daty, ilości),
 * dzięki czemu szablon wyłącznie wyświetla tekst i nie zawiera logiki.
 */
record LineSheetPdfModel(String languageTag,
                         Brand brand,
                         String referenceNumber,
                         String generatedAt,
                         List<Field> client,
                         Contact representative,
                         String message,
                         List<Row> rows,
                         Totals totals) {

    /** @param logoDataUri logo jako {@code data:} URI albo {@code null} (wtedy wordmark z nazwy) */
    record Brand(String name, String logoDataUri, String accentColor, List<String> footerParts) {
    }

    /** @param labelKey klucz etykiety w pakiecie komunikatów */
    record Field(String labelKey, String value) {
    }

    record Contact(String name, String email, String phone) {
    }

    /**
     * Wiersz = pełna rozmiarówka modelu w kolorze (D28).
     * @param thumbnail miniatura jako {@code data:} URI albo {@code null} (placeholder)
     * @param sizeRange rozmiarówka, np. „36–46”
     * @param packs     liczba paczek albo „–”, gdy rozmiary mają różne ilości (dane sprzed D28)
     * @param value     wartość hurtowa wiersza albo {@code null}, gdy brak ilości
     */
    record Row(String thumbnail,
               String productName,
               String styleCode,
               String color,
               String sizeRange,
               String packs,
               String pieces,
               String wholesalePrice,
               String retailPrice,
               String value,
               List<SizeCode> codes) {
    }

    record SizeCode(String size, String ean) {
    }

    /**
     * @param totalQuantity  suma ilości lub {@code null}, gdy klient nie podał żadnej
     * @param wholesaleValue wartość hurtowa pozycji z ilością lub {@code null}
     * @param partial        część pozycji nie ma ilości — wartość dotyczy tylko pozycji z ilością
     */
    record Totals(int positions, String totalPacks, String totalQuantity, String wholesaleValue, boolean partial) {
    }
}
