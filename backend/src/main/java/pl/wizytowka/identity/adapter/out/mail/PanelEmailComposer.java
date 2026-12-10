package pl.wizytowka.identity.adapter.out.mail;

import org.springframework.stereotype.Component;
import pl.wizytowka.identity.application.port.out.EmailComposer;
import pl.wizytowka.identity.domain.EmailContent;
import pl.wizytowka.identity.domain.EmailTemplateKind;
import pl.wizytowka.identity.domain.RenderedEmail;
import pl.wizytowka.shared.domain.CatalogLanguage;

/** Podgląd i wysyłka testowa e-maili z panelu (D34) — ten sam układ co prawdziwe wiadomości. */
@Component
class PanelEmailComposer implements EmailComposer {

    static final String TEST_PREFIX = "[TEST] ";

    private final TransactionalEmailAssembler assembler;
    private final MailTransport transport;

    PanelEmailComposer(TransactionalEmailAssembler assembler, MailTransport transport) {
        this.assembler = assembler;
        this.transport = transport;
    }

    @Override
    public RenderedEmail preview(EmailTemplateKind kind, CatalogLanguage language, EmailContent content) {
        return assembler.preview(kind, language, content);
    }

    @Override
    public void sendTest(String to, RenderedEmail email) {
        transport.send(to, new RenderedEmail(TEST_PREFIX + email.subject(), email.html(), email.text()), "test");
    }

    @Override
    public boolean deliveryEnabled() {
        return transport.enabled();
    }
}
