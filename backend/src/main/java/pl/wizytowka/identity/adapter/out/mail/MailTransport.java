package pl.wizytowka.identity.adapter.out.mail;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PreDestroy;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import pl.wizytowka.identity.domain.RenderedEmail;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Wysyłka przez SMTP ({@code spring.mail.*}) jako {@code multipart/alternative} (tekst + HTML). Wysyłka odbywa
 * się w tle: odpowiedź API nie czeka na serwer poczty (czas odpowiedzi nie zdradza, czy konto istnieje), a błąd
 * wysyłki jest tylko logowany.
 *
 * <p>Gdy {@code showroom.mail.enabled=false} (dev), wersja tekstowa wiadomości trafia do logu — razem z linkiem
 * z tokenem, dlatego ten tryb jest wyłącznie lokalny.</p>
 *
 * <p>Metryka {@code showroom.mail.sent} (Grafana, D29): liczba wiadomości według szablonu i wyniku
 * ({@code sent}, {@code failed}, {@code disabled}), bez adresów i treści.</p>
 */
@Component
class MailTransport {

    private static final Logger log = LoggerFactory.getLogger(MailTransport.class);

    static final String METRIC = "showroom.mail.sent";

    private final MailProperties properties;
    private final JavaMailSender sender;
    private final MeterRegistry meters;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    MailTransport(MailProperties properties, ObjectProvider<JavaMailSender> sender, MeterRegistry meters) {
        this.properties = properties;
        this.meters = meters;
        this.sender = sender.getIfAvailable();
        if (properties.enabled() && this.sender == null) {
            throw new IllegalStateException("showroom.mail.enabled=true requires an SMTP server (spring.mail.host)");
        }
        if (!properties.enabled()) {
            log.warn("Transactional e-mails are disabled (showroom.mail.enabled=false) — messages are only logged");
        }
    }

    boolean enabled() {
        return properties.enabled();
    }

    /** @param template nazwa szablonu do metryki, np. {@code verify_email} albo {@code test} */
    void send(String to, RenderedEmail email, String template) {
        if (!properties.enabled()) {
            log.info("[e-mail disabled] to={} subject=\"{}\"\n{}", to, email.subject(), email.text());
            count(template, "disabled");
            return;
        }
        executor.submit(() -> {
            try {
                MimeMessage message = sender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
                helper.setFrom(properties.from());
                helper.setTo(to);
                helper.setSubject(email.subject());
                helper.setText(email.text(), email.html());
                sender.send(message);
                count(template, "sent");
            } catch (MessagingException | RuntimeException e) {
                // nie logujemy adresu odbiorcy ani treści (link z tokenem)
                log.warn("Sending transactional e-mail failed: {}", e.getMessage());
                count(template, "failed");
            }
        });
    }

    private void count(String template, String outcome) {
        Counter.builder(METRIC)
                .description("Transactional e-mails by template and outcome")
                .tag("template", template)
                .tag("outcome", outcome)
                .register(meters)
                .increment();
    }

    @PreDestroy
    void shutdown() {
        executor.close();
    }
}
