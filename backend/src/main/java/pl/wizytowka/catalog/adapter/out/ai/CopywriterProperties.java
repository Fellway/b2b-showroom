package pl.wizytowka.catalog.adapter.out.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Opisy i tłumaczenia modeli przez Claude API (D39).
 *
 * @param apiKey  klucz z Claude Console; pusty = funkcja wyłączona, panel nie pokazuje przycisków
 * @param model   identyfikator modelu Claude
 * @param baseUrl adres API (w testach lokalny serwer)
 * @param timeout czas na jedną próbę; dwie próby muszą się zmieścić w 100 s, po których Cloudflare zrywa żądanie
 */
@ConfigurationProperties("showroom.ai")
public record CopywriterProperties(String apiKey,
                                   @DefaultValue("claude-opus-5-5") String model,
                                   @DefaultValue("https://api.anthropic.com") String baseUrl,
                                   @DefaultValue("45s") Duration timeout) {

    boolean enabled() {
        return apiKey != null && !apiKey.isBlank();
    }

    /** Rekord wypisałby klucz w logu. */
    @Override
    public String toString() {
        return "CopywriterProperties[enabled=" + enabled() + ", model=" + model + "]";
    }
}
