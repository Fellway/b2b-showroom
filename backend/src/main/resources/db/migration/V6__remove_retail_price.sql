-- =====================================================================
-- Rezygnacja z sugerowanej ceny detalicznej (D33)
--
-- Marka pokazuje kupcom wyłącznie cenę hurtową netto. Sugerowana cena detaliczna (MSRP/RRP) znika
-- z modeli i z migawek pozycji zestawień. Wcześniej wygenerowane pliki PDF zostają bez zmian.
-- =====================================================================

alter table product
    drop constraint ck_product_retail_price,
    drop column retail_price;

alter table line_sheet_item
    drop constraint ck_line_sheet_item_prices,
    drop column retail_price,
    add constraint ck_line_sheet_item_prices check (wholesale_price > 0);
