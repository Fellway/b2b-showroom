package pl.wizytowka.identity.adapter.out.mail;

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
 */
@Component
class MailTransport {

    private static final Logger log = LoggerFactory.getLogger(MailTransport.class);

    private final MailProperties properties;
    private final JavaMailSender sender;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    MailTransport(MailProperties properties, ObjectProvider<JavaMailSender> sender) {
        this.properties = properties;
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

    void send(String to, RenderedEmail email) {
        if (!properties.enabled()) {
            log.info("[e-mail disabled] to={} subject=\"{}\"\n{}", to, email.subject(), email.text());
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
            } catch (MessagingException | RuntimeException e) {
                // nie logujemy adresu odbiorcy ani treści (link z tokenem)
                log.warn("Sending transactional e-mail failed: {}", e.getMessage());
            }
        });
    }

    @PreDestroy
    void shutdown() {
        executor.close();
    }
}
