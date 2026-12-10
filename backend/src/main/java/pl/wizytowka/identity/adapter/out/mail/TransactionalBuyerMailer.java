package pl.wizytowka.identity.adapter.out.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import pl.wizytowka.identity.application.port.in.EmailTemplateQuery;
import pl.wizytowka.identity.application.port.out.BuyerMailer;
import pl.wizytowka.identity.domain.EmailContent;
import pl.wizytowka.identity.domain.EmailTemplateDefaults;
import pl.wizytowka.identity.domain.EmailTemplateKind;
import pl.wizytowka.identity.domain.RenderedEmail;
import pl.wizytowka.shared.domain.CatalogLanguage;

import java.util.List;
import java.util.Locale;

/**
 * E-maile transakcyjne kont kupców (D23) z treścią edytowalną w panelu (D34). Treść to własna wersja marki albo
 * wzór; do wiadomości trafiają wyłącznie wartości aplikacji (nazwa marki, czas ważności, link z tokenem) — nigdy
 * dane wpisane przez kupca.
 */
@Component
class TransactionalBuyerMailer implements BuyerMailer {

    private static final Logger log = LoggerFactory.getLogger(TransactionalBuyerMailer.class);

    private final EmailTemplateQuery templates;
    private final TransactionalEmailAssembler assembler;
    private final MailTransport transport;

    TransactionalBuyerMailer(EmailTemplateQuery templates, TransactionalEmailAssembler assembler,
                             MailTransport transport) {
        this.templates = templates;
        this.assembler = assembler;
        this.transport = transport;
    }

    @Override
    public void sendEmailVerification(String to, CatalogLanguage language, String rawToken) {
        send(to, EmailTemplateKind.VERIFY_EMAIL, language, rawToken);
    }

    @Override
    public void sendAccountAlreadyExists(String to, CatalogLanguage language) {
        send(to, EmailTemplateKind.ACCOUNT_EXISTS, language, null);
    }

    @Override
    public void sendAccountApproved(String to, CatalogLanguage language) {
        send(to, EmailTemplateKind.ACCOUNT_APPROVED, language, null);
    }

    @Override
    public void sendAccountRejected(String to, CatalogLanguage language) {
        send(to, EmailTemplateKind.ACCOUNT_REJECTED, language, null);
    }

    @Override
    public void sendPasswordReset(String to, CatalogLanguage language, String rawToken) {
        send(to, EmailTemplateKind.PASSWORD_RESET, language, rawToken);
    }

    @Override
    public void sendAccountDeleted(String to, CatalogLanguage language) {
        send(to, EmailTemplateKind.ACCOUNT_DELETED, language, null);
    }

    @Override
    public void notifyStaffAboutPendingBuyer(List<String> staffEmails) {
        if (staffEmails.isEmpty()) {
            return;
        }
        RenderedEmail email = compose(EmailTemplateKind.STAFF_PENDING_BUYER, CatalogLanguage.DEFAULT, null);
        staffEmails.forEach(to -> transport.send(to, email, metricName(EmailTemplateKind.STAFF_PENDING_BUYER)));
    }

    private void send(String to, EmailTemplateKind kind, CatalogLanguage language, String rawToken) {
        transport.send(to, compose(kind, language, rawToken), metricName(kind));
    }

    /** Nazwa szablonu w metryce {@code showroom.mail.sent}, np. {@code verify_email}. */
    private static String metricName(EmailTemplateKind kind) {
        return kind.name().toLowerCase(Locale.ROOT);
    }

    private RenderedEmail compose(EmailTemplateKind kind, CatalogLanguage language, String rawToken) {
        return assembler.assemble(kind, language, content(kind, language), rawToken);
    }

    /** Awaria odczytu własnej treści nie może zatrzymać e-maila (np. resetu hasła) — wtedy wychodzi wzór. */
    private EmailContent content(EmailTemplateKind kind, CatalogLanguage language) {
        try {
            return templates.effectiveContent(kind, language);
        } catch (RuntimeException e) {
            log.warn("Cannot load e-mail template {} — using the default: {}", kind, e.getMessage());
            return EmailTemplateDefaults.content(kind, language);
        }
    }
}
