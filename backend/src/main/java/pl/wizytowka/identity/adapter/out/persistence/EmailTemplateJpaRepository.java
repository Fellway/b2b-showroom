package pl.wizytowka.identity.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import pl.wizytowka.identity.domain.EmailTemplateKind;

interface EmailTemplateJpaRepository extends JpaRepository<EmailTemplateJpaEntity, EmailTemplateKind> {
}
