package pl.wizytowka.shared.domain;

/** Usługa zewnętrzna (np. Claude API) nie odpowiedziała albo nie jest skonfigurowana — HTTP 503. */
public final class ExternalServiceException extends DomainException {

    public ExternalServiceException(String code, String message) {
        super(code, message);
    }
}
