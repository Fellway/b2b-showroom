-- =====================================================================
-- Marka nie używa kodów EAN, a kolejność rozmiarów wynika z ich kodów (D37)
--
-- 1. Warianty identyfikuje wyłącznie SKU: znika kolumna ean (z unikalnością i kontrolą formatu) z product_variant
--    oraz z migawek pozycji zestawień. Wcześniej wygenerowane pliki PDF zostają bez zmian.
-- 2. Rozmiary sortuje aplikacja (liczby rosnąco, potem XS…XXL, reszta alfabetycznie), więc ręczny
--    sort_order rozmiaru nie jest już potrzebny.
-- =====================================================================

alter table product_variant
    drop constraint uq_variant_ean,
    drop constraint ck_variant_ean,
    drop column ean;

alter table line_sheet_item
    drop column ean;

alter table size
    drop column sort_order;
