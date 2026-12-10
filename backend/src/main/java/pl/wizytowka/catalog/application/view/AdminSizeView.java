package pl.wizytowka.catalog.application.view;

import java.util.UUID;

/** Rozmiar w panelu; lista jest już w kolejności rozmiarówki ({@code SizeOrder}). */
public record AdminSizeView(UUID id, String code, long variantCount, long version) {
}
