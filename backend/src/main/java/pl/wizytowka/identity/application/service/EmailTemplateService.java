package pl.wizytowka.identity.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.wizytowka.identity.application.port.in.EmailTemplateQuery;
import pl.wizytowka.identity.application.port.in.EmailTemplateSummaryView;
import pl.wizytowka.identity.application.port.in.EmailTemplateView;
import pl.wizytowka.identity.application.port.in.ManageEmailTemplatesUseCase;
import pl.wizytowka.identity.application.port.in.TestEmailResult;
import pl.wizytowka.identity.application.port.out.AdminUserRepository;
import pl.wizytowka.identity.application.port.out.EmailComposer;
import pl.wizytowka.identity.application.port.out.EmailTemplateRepository;
import pl.wizytowka.identity.domain.AdminUser;
import pl.wizytowka.identity.domain.AdminUserId;
import pl.wizytowka.identity.domain.EmailContent;
import pl.wizytowka.identity.domain.EmailTemplate;
import pl.wizytowka.identity.domain.EmailTemplateKind;
import pl.wizytowka.identity.domain.RenderedEmail;
import pl.wizytowka.shared.application.Versions;
import pl.wizytowka.shared.domain.BusinessRuleViolationException;
import pl.wizytowka.shared.domain.CatalogLanguage;
import pl.wizytowka.shared.domain.ResourceNotFoundException;

import java.time.Clock;
import java.util.Arrays;
import java.util.List;

@Service
@Transactional
class EmailTemplateService implements ManageEmailTemplatesUseCase, EmailTemplateQuery {

    private final EmailTemplateRepository templates;
    private final AdminUserRepository users;
    private final EmailComposer composer;
    private final Clock clock;

    EmailTemplateService(EmailTemplateRepository templates, AdminUserRepository users, EmailComposer composer,
                         Clock clock) {
        this.templates = templates;
        this.users = users;
        this.composer = composer;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public EmailContent effectiveContent(EmailTemplateKind kind, CatalogLanguage language) {
        return load(kind).effective(language);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EmailTemplateSummaryView> overview() {
        return EmailTemplateSummaryView.of(Arrays.stream(EmailTemplateKind.values()).map(this::load).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public EmailTemplateView template(EmailTemplateKind kind) {
        return EmailTemplateView.of(load(kind));
    }

    @Override
    public EmailTemplateView customize(EmailTemplateKind kind, CatalogLanguage language, long expectedVersion,
                                       EmailContent content, AdminUserId actor) {
        EmailTemplate template = load(kind);
        Versions.require(expectedVersion, template.version());
        template.customize(language, content, actor.value(), clock.instant());
        templates.save(template);
        return EmailTemplateView.of(load(kind));
    }

    @Override
    public EmailTemplateView resetToDefault(EmailTemplateKind kind, CatalogLanguage language, long expectedVersion,
                                            AdminUserId actor) {
        EmailTemplate template = load(kind);
        Versions.require(expectedVersion, template.version());
        if (template.isCustomized(language)) {
            template.resetToDefault(language, actor.value(), clock.instant());
            templates.save(template);
        }
        return EmailTemplateView.of(load(kind));
    }

    @Override
    @Transactional(readOnly = true)
    public RenderedEmail preview(EmailTemplateKind kind, CatalogLanguage language, EmailContent content) {
        return composer.preview(kind, checkedLanguage(kind, language), validated(kind, content));
    }

    @Override
    @Transactional(readOnly = true)
    public TestEmailResult sendTest(EmailTemplateKind kind, CatalogLanguage language, EmailContent content,
                                    AdminUserId actor) {
        AdminUser admin = users.findById(actor)
                .orElseThrow(() -> new ResourceNotFoundException("identity.admin.not-found", "Admin user not found"));
        RenderedEmail email = composer.preview(kind, checkedLanguage(kind, language), validated(kind, content));
        composer.sendTest(admin.email(), email);
        return new TestEmailResult(admin.email(), composer.deliveryEnabled());
    }

    private EmailTemplate load(EmailTemplateKind kind) {
        return templates.findByKind(kind).orElseGet(() -> EmailTemplate.defaults(kind));
    }

    private static EmailContent validated(EmailTemplateKind kind, EmailContent content) {
        content.validateFor(kind);
        return content;
    }

    private static CatalogLanguage checkedLanguage(EmailTemplateKind kind, CatalogLanguage language) {
        if (!kind.supports(language)) {
            throw new BusinessRuleViolationException("identity.email-template.language",
                    "E-mail " + kind.slug() + " is not sent in language " + language.code());
        }
        return language;
    }
}
