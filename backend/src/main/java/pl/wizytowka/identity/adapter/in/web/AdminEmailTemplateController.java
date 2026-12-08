package pl.wizytowka.identity.adapter.in.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.wizytowka.identity.application.port.in.EmailTemplateSummaryView;
import pl.wizytowka.identity.application.port.in.EmailTemplateView;
import pl.wizytowka.identity.application.port.in.ManageEmailTemplatesUseCase;
import pl.wizytowka.identity.application.port.in.TestEmailResult;
import pl.wizytowka.identity.domain.AdminUserId;
import pl.wizytowka.identity.domain.EmailContent;
import pl.wizytowka.identity.domain.EmailTemplateKind;
import pl.wizytowka.identity.domain.RenderedEmail;
import pl.wizytowka.shared.domain.CatalogLanguage;
import pl.wizytowka.shared.domain.InvalidValueException;

import java.util.List;
import java.util.UUID;

/**
 * Treści e-maili transakcyjnych w panelu (D34). Odczyt i podgląd: ADMIN i EDITOR; zapis, przywrócenie wzoru
 * i wysyłka testowa: tylko ADMIN (reguły w SecurityConfig). Wysyłka testowa idzie wyłącznie na adres
 * zalogowanego członka zespołu i ma limit zapytań.
 */
@RestController
@RequestMapping("/api/v1/admin/email-templates")
class AdminEmailTemplateController {

    private final ManageEmailTemplatesUseCase manage;

    AdminEmailTemplateController(ManageEmailTemplatesUseCase manage) {
        this.manage = manage;
    }

    @GetMapping
    List<EmailTemplateSummaryView> overview() {
        return manage.overview();
    }

    @GetMapping("/{kind}")
    EmailTemplateView template(@PathVariable String kind) {
        return manage.template(EmailTemplateKind.fromSlug(kind));
    }

    @PutMapping("/{kind}/{language}")
    EmailTemplateView customize(@AuthenticationPrincipal Jwt jwt, @PathVariable String kind,
                                @PathVariable String language, @Valid @RequestBody CustomizeRequest request) {
        return manage.customize(EmailTemplateKind.fromSlug(kind), language(language), request.version(),
                request.content().toDomain(), actor(jwt));
    }

    @PostMapping("/{kind}/{language}/reset")
    EmailTemplateView reset(@AuthenticationPrincipal Jwt jwt, @PathVariable String kind,
                            @PathVariable String language, @Valid @RequestBody ResetRequest request) {
        return manage.resetToDefault(EmailTemplateKind.fromSlug(kind), language(language), request.version(),
                actor(jwt));
    }

    @PostMapping("/{kind}/preview")
    RenderedEmail preview(@PathVariable String kind, @Valid @RequestBody PreviewRequest request) {
        return manage.preview(EmailTemplateKind.fromSlug(kind), language(request.language()),
                request.content().toDomain());
    }

    @PostMapping("/{kind}/test")
    @ResponseStatus(HttpStatus.ACCEPTED)
    TestEmailResult sendTest(@AuthenticationPrincipal Jwt jwt, @PathVariable String kind,
                             @Valid @RequestBody PreviewRequest request) {
        return manage.sendTest(EmailTemplateKind.fromSlug(kind), language(request.language()),
                request.content().toDomain(), actor(jwt));
    }

    private static AdminUserId actor(Jwt jwt) {
        return AdminUserId.of(UUID.fromString(jwt.getSubject()));
    }

    private static CatalogLanguage language(String code) {
        return CatalogLanguage.fromCode(code).orElseThrow(() ->
                new InvalidValueException("identity.email-template.language", "Unsupported language: " + code));
    }

    /** Pola treści; limity jak w domenie (tam też walidacja zmiennych). */
    record ContentRequest(@Size(max = EmailContent.MAX_SUBJECT) String subject,
                          @Size(max = EmailContent.MAX_HEADING) String heading,
                          @Size(max = EmailContent.MAX_BODY) String body,
                          @Size(max = EmailContent.MAX_BUTTON) String buttonLabel,
                          @Size(max = EmailContent.MAX_FOOTNOTE) String footnote) {

        EmailContent toDomain() {
            return new EmailContent(subject, heading, body, buttonLabel, footnote);
        }
    }

    record CustomizeRequest(@NotNull @Valid ContentRequest content, @NotNull @PositiveOrZero Long version) {
    }

    record ResetRequest(@NotNull @PositiveOrZero Long version) {
    }

    record PreviewRequest(@NotBlank String language, @NotNull @Valid ContentRequest content) {
    }
}
