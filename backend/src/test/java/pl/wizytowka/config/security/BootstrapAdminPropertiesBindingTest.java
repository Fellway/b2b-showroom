package pl.wizytowka.config.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

/**
 * Pierwsze konto ADMIN musi dać się skonfigurować zmiennymi SHOWROOM_ADMIN_EMAIL / SHOWROOM_ADMIN_PASSWORD
 * z głównego application.yml. Regresja: blok bootstrap-admin trafił wcięciem pod showroom.mail i na produkcji
 * konto po cichu nie powstawało.
 */
class BootstrapAdminPropertiesBindingTest {

    @Test
    void bindsBootstrapAdminFromEnvironmentVariablesThroughApplicationYml() throws IOException {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("env", Map.of(
                "SHOWROOM_ADMIN_EMAIL", "admin@example.test",
                "SHOWROOM_ADMIN_PASSWORD", "correct-horse-battery")));
        new YamlPropertySourceLoader()
                .load("application.yml", new ClassPathResource("application.yml"))
                .forEach(environment.getPropertySources()::addLast);

        BootstrapAdminProperties properties = Binder.get(environment)
                .bind("showroom.security.bootstrap-admin", BootstrapAdminProperties.class)
                .orElseThrow(() -> new AssertionError("showroom.security.bootstrap-admin nie jest ustawione"));

        assertThat(properties.isConfigured()).isTrue();
        assertThat(properties.email()).isEqualTo("admin@example.test");
        assertThat(properties.password()).isEqualTo("correct-horse-battery");
    }
}
