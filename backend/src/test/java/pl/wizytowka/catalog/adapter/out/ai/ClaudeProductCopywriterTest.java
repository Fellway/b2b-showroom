package pl.wizytowka.catalog.adapter.out.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pl.wizytowka.catalog.application.port.out.ProductCopywriter.Brief;
import pl.wizytowka.catalog.domain.ProductTranslation;
import pl.wizytowka.shared.domain.BusinessRuleViolationException;
import pl.wizytowka.shared.domain.CatalogLanguage;
import pl.wizytowka.shared.domain.DomainException;
import pl.wizytowka.shared.domain.ExternalServiceException;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Prawdziwy klient SDK rozmawia z lokalnym serwerem HTTP: sprawdzamy żądanie i obsługę odpowiedzi. */
class ClaudeProductCopywriterTest {

    static final ObjectMapper JSON = new ObjectMapper();
    static final String FOREIGN = """
            "english":{"name":"Klara midi dress","description":"A wrap dress.","careNote":""},
            "czech":{"name":"Midi šaty Klara","description":"Zavinovací šaty.","careNote":""},
            "ukrainian":{"name":"Сукня міді Клара","description":"Сукня на запах.","careNote":""}""";
    static final ProductTranslation POLISH = new ProductTranslation("Sukienka midi Klara", "Kopertowa sukienka.", null);

    final List<JsonNode> requests = new CopyOnWriteArrayList<>();
    final List<Map<String, List<String>>> headers = new CopyOnWriteArrayList<>();
    HttpServer server;
    int status = 200;
    String body;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            headers.add(Map.copyOf(exchange.getRequestHeaders()));
            requests.add(JSON.readTree(exchange.getRequestBody()));
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void describesProductInAllLanguagesWithOneRequest() throws Exception {
        body = message("end_turn", "{\"polishDescription\":\"Sukienka z wiązaniem w talii.\"," + FOREIGN + "}");

        Map<CatalogLanguage, ProductTranslation> texts = copywriter("test-key")
                .describe(new Brief(ProductTranslation.named("Sukienka midi Klara"), "Sukienki", "kopertowa, wiskoza"));

        assertThat(texts).containsOnlyKeys(CatalogLanguage.values());
        assertThat(texts.get(CatalogLanguage.PL).description()).isEqualTo("Sukienka z wiązaniem w talii.");
        assertThat(texts.get(CatalogLanguage.UK))
                .isEqualTo(new ProductTranslation("Сукня міді Клара", "Сукня на запах.", null));

        assertThat(requests).hasSize(1);
        JsonNode request = requests.getFirst();
        assertThat(request.path("model").asText()).isEqualTo("claude-opus-5-5");
        assertThat(request.path("messages").toString()).contains("Sukienka midi Klara", "Sukienki", "kopertowa, wiskoza");
        assertThat(request.path("output_config").path("format").path("type").asText()).isEqualTo("json_schema");
        assertThat(request.path("fallbacks").asText()).isEqualTo("default");
        assertThat(headers.getFirst().toString()).contains("test-key", "server-side-fallback-2026-07-01");
    }

    @Test
    void translatesWithoutPolishInResult() throws Exception {
        body = message("end_turn", "{" + FOREIGN + "}");

        Map<CatalogLanguage, ProductTranslation> texts = copywriter("test-key").translate(POLISH);

        assertThat(texts).containsOnlyKeys(CatalogLanguage.EN, CatalogLanguage.CS, CatalogLanguage.UK);
        assertThat(texts.get(CatalogLanguage.EN).name()).isEqualTo("Klara midi dress");
    }

    @Test
    void isUnavailableWithoutApiKey() {
        ClaudeProductCopywriter copywriter = copywriter(" ");

        assertThat(copywriter.isAvailable()).isFalse();
        assertCode(copywriter, ExternalServiceException.class, "catalog.copy.not-configured");
        assertThat(requests).isEmpty();
    }

    @Test
    void reportsRejectedKeyAsAccountProblem() {
        fail(401, "authentication_error");
        assertCode(copywriter("bad-key"), ExternalServiceException.class, "catalog.copy.account");
    }

    @Test
    void reportsMissingFundsAsAccountProblem() {
        fail(402, "billing_error");
        assertCode(copywriter("test-key"), ExternalServiceException.class, "catalog.copy.account");
    }

    @Test
    void retriesOnceWhenOverloaded() {
        fail(529, "overloaded_error");
        assertCode(copywriter("test-key"), ExternalServiceException.class, "catalog.copy.unavailable");
        assertThat(requests).hasSize(2);
    }

    @Test
    void reportsRefusal() throws Exception {
        body = message("refusal", "");
        assertCode(copywriter("test-key"), BusinessRuleViolationException.class, "catalog.copy.refused");
    }

    @Test
    void rejectsTruncatedAndUnusableAnswers() throws Exception {
        body = message("max_tokens", "{\"english\":{\"name\":\"Kla");
        assertCode(copywriter("test-key"), ExternalServiceException.class, "catalog.copy.unavailable");

        body = message("end_turn", "{" + FOREIGN.replace("Klara midi dress", "") + "}");
        assertCode(copywriter("test-key"), ExternalServiceException.class, "catalog.copy.unavailable");
    }

    @Test
    void doesNotExposeKeyInProperties() {
        assertThat(properties("secret-key").toString()).doesNotContain("secret-key");
    }

    private ClaudeProductCopywriter copywriter(String key) {
        return new ClaudeProductCopywriter(properties(key));
    }

    private CopywriterProperties properties(String key) {
        return new CopywriterProperties(key, "claude-opus-5-5",
                "http://localhost:" + server.getAddress().getPort(), Duration.ofSeconds(5));
    }

    private void fail(int status, String type) {
        this.status = status;
        this.body = "{\"type\":\"error\",\"error\":{\"type\":\"" + type + "\",\"message\":\"test\"}}";
    }

    private static void assertCode(ClaudeProductCopywriter copywriter, Class<? extends DomainException> type, String code) {
        assertThatThrownBy(() -> copywriter.translate(POLISH)).isInstanceOf(type)
                .extracting("code").isEqualTo(code);
    }

    private static String message(String stopReason, String text) throws IOException {
        return JSON.writeValueAsString(Map.of(
                "id", "msg_test", "type", "message", "role", "assistant", "model", "claude-opus-5-5",
                "content", text.isEmpty() ? List.of() : List.of(Map.of("type", "text", "text", text)),
                "stop_reason", stopReason,
                "usage", Map.of("input_tokens", 500, "output_tokens", 700)));
    }
}
