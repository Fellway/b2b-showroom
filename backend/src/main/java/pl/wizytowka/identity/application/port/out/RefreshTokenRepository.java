package pl.wizytowka.identity.application.port.out;

import pl.wizytowka.identity.domain.AdminUserId;

import java.time.Instant;

/** Sesje panelu — osobny magazyn niż sesje kupców ({@link BuyerRefreshTokenRepository}). */
public interface RefreshTokenRepository extends RefreshTokenStore {

    void revokeAllOfUser(AdminUserId adminUserId, Instant now);
}
