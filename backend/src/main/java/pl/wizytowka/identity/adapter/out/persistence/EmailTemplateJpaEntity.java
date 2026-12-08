package pl.wizytowka.identity.adapter.out.persistence;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import pl.wizytowka.identity.domain.EmailTemplateKind;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "email_template")
class EmailTemplateJpaEntity {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "kind", length = 32)
    EmailTemplateKind kind;

    @Column(name = "updated_at")
    Instant updatedAt;

    @Column(name = "updated_by")
    UUID updatedBy;

    /** Klucz: kod języka ({@code pl}, {@code en}…). */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "email_template_text", joinColumns = @JoinColumn(name = "kind"))
    @MapKeyColumn(name = "language", length = 2)
    Map<String, Text> texts = new HashMap<>();

    @Version
    @Column(name = "version", nullable = false)
    Long version;

    protected EmailTemplateJpaEntity() {
    }

    EmailTemplateJpaEntity(EmailTemplateKind kind) {
        this.kind = kind;
    }

    @Embeddable
    static class Text {

        @Column(name = "subject", nullable = false, length = 150)
        String subject;

        @Column(name = "heading", nullable = false, length = 150)
        String heading;

        @Column(name = "body", nullable = false, length = 3000)
        String body;

        @Column(name = "button_label", nullable = false, length = 60)
        String buttonLabel;

        @Column(name = "footnote", length = 1500)
        String footnote;

        protected Text() {
        }

        Text(String subject, String heading, String body, String buttonLabel, String footnote) {
            this.subject = subject;
            this.heading = heading;
            this.body = body;
            this.buttonLabel = buttonLabel;
            this.footnote = footnote;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Text other && Objects.equals(subject, other.subject)
                    && Objects.equals(heading, other.heading) && Objects.equals(body, other.body)
                    && Objects.equals(buttonLabel, other.buttonLabel) && Objects.equals(footnote, other.footnote);
        }

        @Override
        public int hashCode() {
            return Objects.hash(subject, heading, body, buttonLabel, footnote);
        }
    }
}
