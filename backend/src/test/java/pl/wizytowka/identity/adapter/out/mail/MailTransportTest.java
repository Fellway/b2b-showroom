package pl.wizytowka.identity.adapter.out.mail;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mail.javamail.JavaMailSender;
import pl.wizytowka.identity.domain.RenderedEmail;

import static org.assertj.core.api.Assertions.assertThat;

/** Metryka wysłanych e-maili (D29): każda wiadomość jest liczona według szablonu i wyniku. */
class MailTransportTest {

    @Test
    void countsMessagesByTemplateAndOutcomeWhenDeliveryIsDisabled() {
        SimpleMeterRegistry meters = new SimpleMeterRegistry();
        MailProperties properties = new MailProperties(false, "Showroom <b2b@example.test>", "https://example.test", null);
        MailTransport transport = new MailTransport(properties,
                new StaticListableBeanFactory().getBeanProvider(JavaMailSender.class), meters);
        RenderedEmail email = new RenderedEmail("Temat", "<p>Treść</p>", "Treść");

        transport.send("kupiec@example.test", email, "verify_email");
        transport.send("kupiec@example.test", email, "verify_email");
        transport.send("admin@example.test", email, "test");

        assertThat(meters.get(MailTransport.METRIC).tags("template", "verify_email", "outcome", "disabled").counter().count())
                .isEqualTo(2);
        assertThat(meters.get(MailTransport.METRIC).tags("template", "test", "outcome", "disabled").counter().count())
                .isEqualTo(1);
    }
}
