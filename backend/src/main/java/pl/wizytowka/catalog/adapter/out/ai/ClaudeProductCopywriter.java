package pl.wizytowka.catalog.adapter.out.ai;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.PaymentRequiredException;
import com.anthropic.errors.PermissionDeniedException;
import com.anthropic.errors.UnauthorizedException;
import com.anthropic.models.EnforcedSpendLimitReachedException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.beta.messages.StructuredMessage;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import pl.wizytowka.catalog.application.port.out.ProductCopywriter;
import pl.wizytowka.catalog.domain.ProductTranslation;
import pl.wizytowka.shared.domain.BusinessRuleViolationException;
import pl.wizytowka.shared.domain.CatalogLanguage;
import pl.wizytowka.shared.domain.ExternalServiceException;
import pl.wizytowka.shared.domain.InvalidValueException;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Teksty o modelach z Claude API (D39). Jedno zapytanie zwraca od razu wszystkie języki w ustalonym kształcie
 * (structured outputs). Do API trafiają tylko dane wyrobu, nigdy dane kupców.
 */
@Component
class ClaudeProductCopywriter implements ProductCopywriter {

    private static final Logger log = LoggerFactory.getLogger(ClaudeProductCopywriter.class);

    /** Zapas na namysł modelu i trzy tłumaczenia; płaci się za faktycznie użyte tokeny. */
    private static final long MAX_TOKENS = 16_000;
    /** Ktoś czeka przed formularzem, więc jedna ponowna próba zamiast domyślnych dwóch. */
    private static final int MAX_RETRIES = 1;

    private static final String RULES = """
            You write product copy for the wholesale catalogue of a Polish womenswear brand that designs and sews \
            its clothes in Poland. The readers are boutique owners deciding what to order for their shops.

            Facts:
            - Use only the facts given in the request. Never add composition, fabric properties, certificates, \
            origin, measurements, colours, prices, availability or delivery terms that are not stated there.
            - If little is known, write less. A short accurate text is better than a padded one.

            Style:
            - Calm, concrete and matter-of-fact, in the register of COS or Arket. Describe the cut, details and \
            how the garment can be worn.
            - No exclamation marks, emoji, superlatives, rhetorical questions, lists, headings or markdown.
            - Never use an em dash or a spaced en dash. Use a full stop, comma or colon instead.

            Translations (English, Czech, Ukrainian):
            - They must read as if written by a native fashion copywriter, with the trade terms used in that \
            language, and state exactly the same facts as the Polish text.
            - In product names translate the garment type and keep proper names such as Klara unchanged \
            (in Ukrainian transliterate them).
            - Return an empty string for any text that is missing in Polish.
            """;

    private final CopywriterProperties properties;
    /** {@code null}, gdy nie ma klucza API. */
    private final AnthropicClient client;

    ClaudeProductCopywriter(CopywriterProperties properties) {
        this.properties = properties;
        this.client = properties.enabled()
                ? AnthropicOkHttpClient.builder()
                        .apiKey(properties.apiKey().strip())
                        .baseUrl(properties.baseUrl())
                        .timeout(properties.timeout())
                        .maxRetries(MAX_RETRIES)
                        .build()
                : null;
    }

    @Override
    public boolean isAvailable() {
        return client != null;
    }

    @Override
    public Map<CatalogLanguage, ProductTranslation> describe(Brief brief) {
        DescribedProduct result = ask(DescribedProduct.class, """
                Write a description of this product in Polish (2 to 4 sentences, 200 to 450 characters), \
                then translate the name, the description and the care note.

                Name: %s
                Category: %s
                Keywords from the brand: %s
                Care note: %s
                """.formatted(brief.polish().name(), orNone(brief.category()), brief.keywords(),
                orNone(brief.polish().careInstructions())));
        return texts(() -> {
            Map<CatalogLanguage, ProductTranslation> texts =
                    foreign(result.english(), result.czech(), result.ukrainian());
            texts.put(CatalogLanguage.PL, new ProductTranslation(brief.polish().name(), result.polishDescription(),
                    brief.polish().careInstructions()));
            return texts;
        });
    }

    @Override
    public Map<CatalogLanguage, ProductTranslation> translate(ProductTranslation polish) {
        TranslatedProduct result = ask(TranslatedProduct.class, """
                Translate these Polish product texts. Keep the paragraph breaks of the description.

                Name: %s
                Care note: %s
                Description:
                %s
                """.formatted(polish.name(), orNone(polish.careInstructions()), orNone(polish.description())));
        return texts(() -> foreign(result.english(), result.czech(), result.ukrainian()));
    }

    @PreDestroy
    void close() {
        if (client != null) {
            client.close();
        }
    }

    private <T> T ask(Class<T> shape, String request) {
        if (client == null) {
            throw new ExternalServiceException("catalog.copy.not-configured", "AI copywriting is not configured");
        }
        var params = MessageCreateParams.builder()
                .model(properties.model())
                .maxTokens(MAX_TOKENS)
                .system(RULES)
                .addUserMessage(request)
                // gdy filtr bezpieczeństwa modelu odmówi, API samo powtarza zapytanie na innym modelu
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .fallbacksDefault()
                .outputConfig(shape, BetaOutputConfig.Effort.MEDIUM)
                .build();
        try {
            StructuredMessage<T> message = client.beta().messages().create(params);
            log.info("Claude product copy: {} input and {} output tokens",
                    message.usage().inputTokens(), message.usage().outputTokens());
            BetaStopReason stopReason = message.stopReason().orElse(null);
            if (BetaStopReason.REFUSAL.equals(stopReason)) {
                throw new BusinessRuleViolationException("catalog.copy.refused", "The model declined to write this text");
            }
            if (!BetaStopReason.END_TURN.equals(stopReason)) {
                log.warn("Claude product copy ended early: {}", stopReason);
                throw unavailable();
            }
            return message.content().stream()
                    .flatMap(block -> block.text().stream())
                    .map(text -> text.text())
                    .findFirst()
                    .orElseThrow(ClaudeProductCopywriter::unavailable);
        } catch (UnauthorizedException | PermissionDeniedException | PaymentRequiredException
                 | EnforcedSpendLimitReachedException e) {
            log.error("Claude API rejected the account (HTTP {}): {}", e.statusCode(), e.getMessage());
            throw new ExternalServiceException("catalog.copy.account", "The AI account needs attention");
        } catch (AnthropicServiceException e) {
            log.warn("Claude API error (HTTP {}): {}", e.statusCode(), e.getMessage());
            throw unavailable();
        } catch (AnthropicException e) {
            // brak połączenia, przekroczony czas albo odpowiedź w nieoczekiwanym kształcie
            log.warn("Claude API call failed: {}", e.getMessage());
            throw unavailable();
        }
    }

    /** Tekst niespełniający reguł domeny (np. pusta nazwa) to wada odpowiedzi AI, nie błąd w danych użytkownika. */
    private static Map<CatalogLanguage, ProductTranslation> texts(
            Supplier<Map<CatalogLanguage, ProductTranslation>> mapping) {
        try {
            return mapping.get();
        } catch (InvalidValueException e) {
            log.warn("Claude returned an unusable text: {} ({})", e.getMessage(), e.code());
            throw unavailable();
        }
    }

    private static Map<CatalogLanguage, ProductTranslation> foreign(Texts english, Texts czech, Texts ukrainian) {
        Map<CatalogLanguage, ProductTranslation> texts = new EnumMap<>(CatalogLanguage.class);
        texts.put(CatalogLanguage.EN, english.toDomain());
        texts.put(CatalogLanguage.CS, czech.toDomain());
        texts.put(CatalogLanguage.UK, ukrainian.toDomain());
        return texts;
    }

    private static ExternalServiceException unavailable() {
        return new ExternalServiceException("catalog.copy.unavailable", "The AI service did not return a usable text");
    }

    private static String orNone(String text) {
        return text == null ? "(none)" : text;
    }

    record DescribedProduct(@JsonPropertyDescription("Product description in Polish") String polishDescription,
                            Texts english, Texts czech, Texts ukrainian) {
    }

    record TranslatedProduct(Texts english, Texts czech, Texts ukrainian) {
    }

    record Texts(@JsonPropertyDescription("Product name, at most 200 characters") String name,
                 @JsonPropertyDescription("Product description, empty if there is none") String description,
                 @JsonPropertyDescription("Care note, empty if there is none") String careNote) {

        ProductTranslation toDomain() {
            return new ProductTranslation(name, description, careNote);
        }
    }
}
