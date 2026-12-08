package pl.wizytowka.identity.application.port.out;

import pl.wizytowka.identity.domain.RefreshToken;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Wspólny kontrakt magazynów refresh tokenów panelu i kupców — potrzebny do jednej implementacji rotacji. */
public interface RefreshTokenStore {

    /** Odczyt z blokadą wiersza — współbieżne odświeżenia tym samym tokenem są serializowane. */
    Optional<RefreshToken> findByHashForUpdate(String tokenHash);

    void save(RefreshToken token);

    void revokeFamily(UUID familyId, Instant now);
}
