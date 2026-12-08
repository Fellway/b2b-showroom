package pl.wizytowka.identity.application.service;

import pl.wizytowka.identity.application.port.in.AuthenticationFailedException;
import pl.wizytowka.identity.application.port.out.RefreshTokenStore;
import pl.wizytowka.identity.application.port.out.SecureTokenGenerator;
import pl.wizytowka.identity.domain.RefreshToken;
import pl.wizytowka.identity.domain.TokenHashing;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import static pl.wizytowka.identity.application.port.in.AuthenticationFailedException.INVALID_REFRESH_TOKEN;

/**
 * Rotacja refresh tokenów — jedna implementacja dla sesji panelu i kupców (D23: ta sama mechanika).
 * Token jest jednorazowy: odświeżenie zużywa go i wydaje następny w tej samej rodzinie. Ponowne użycie
 * zużytego tokenu znaczy, że ktoś ma kopię — unieważniamy całą rodzinę (wylogowanie wszędzie).
 * Wywołujący musi działać w transakcji z {@code noRollbackFor = AuthenticationFailedException.class},
 * inaczej unieważnienie rodziny nie przetrwa wyjątku.
 */
final class RefreshTokenRotation {

    private final RefreshTokenStore store;
    private final SecureTokenGenerator tokenGenerator;

    RefreshTokenRotation(RefreshTokenStore store, SecureTokenGenerator tokenGenerator) {
        this.store = store;
        this.tokenGenerator = tokenGenerator;
    }

    /**
     * Zużywa token i zwraca właściciela sesji, jeśli nadal może ją mieć.
     * @param activeSubject właściciel tokenu po {@code subjectId}, pusty, gdy konto nie może już mieć sesji
     */
    <S> Rotated<S> rotate(String rawToken, Instant now, Function<UUID, Optional<S>> activeSubject) {
        RefreshToken token = find(rawToken).orElseThrow(RefreshTokenRotation::invalid);
        if (token.isSpent()) {
            store.revokeFamily(token.familyId(), now);
            throw invalid();
        }
        if (token.isExpired(now)) {
            throw invalid();
        }
        Optional<S> subject = activeSubject.apply(token.subjectId());
        if (subject.isEmpty()) {
            store.revokeFamily(token.familyId(), now);
            throw invalid();
        }
        token.markUsed(now);
        store.save(token);
        return new Rotated<>(subject.get(), token.familyId());
    }

    /** Wydaje nowy token w rodzinie {@code familyId} (nowa sesja = nowa rodzina). W bazie zostaje tylko hash. */
    Issued issue(UUID subjectId, UUID familyId, Instant now, Duration ttl) {
        String rawToken = tokenGenerator.generate();
        RefreshToken token = RefreshToken.issue(subjectId, familyId, TokenHashing.sha256Hex(rawToken), now, ttl);
        store.save(token);
        return new Issued(rawToken, token.expiresAt());
    }

    /** Wylogowanie: unieważnia rodzinę tokenu; nieznany token jest ignorowany. */
    void revoke(String rawToken, Instant now) {
        find(rawToken).ifPresent(token -> store.revokeFamily(token.familyId(), now));
    }

    private Optional<RefreshToken> find(String rawToken) {
        if (!TokenHashing.isPlausibleRawToken(rawToken)) {
            return Optional.empty();
        }
        return store.findByHashForUpdate(TokenHashing.sha256Hex(rawToken));
    }

    private static AuthenticationFailedException invalid() {
        return new AuthenticationFailedException(INVALID_REFRESH_TOKEN);
    }

    record Rotated<S>(S subject, UUID familyId) {
    }

    record Issued(String rawToken, Instant expiresAt) {
    }
}
