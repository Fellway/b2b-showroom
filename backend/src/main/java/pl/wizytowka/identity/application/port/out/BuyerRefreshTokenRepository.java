package pl.wizytowka.identity.application.port.out;

import pl.wizytowka.identity.domain.BuyerAccountId;

import java.time.Instant;

/** Sesje kupców — osobny magazyn niż sesje panelu ({@link RefreshTokenRepository}). */
public interface BuyerRefreshTokenRepository extends RefreshTokenStore {

    void revokeAllOfBuyer(BuyerAccountId buyerAccountId, Instant now);
}
