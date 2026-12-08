package pl.wizytowka.config.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import pl.wizytowka.identity.application.port.in.BuyerLegalUseCase;
import pl.wizytowka.identity.application.service.BuyerPolicy;
import pl.wizytowka.identity.application.service.IdentityPolicy;
import pl.wizytowka.identity.domain.LockoutPolicy;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

import static jakarta.servlet.DispatcherType.ERROR;
import static jakarta.servlet.DispatcherType.FORWARD;

/**
 * Bezstanowe API: panel admina i kupcy (D23) uwierzytelniają się krótko żyjącym JWT (Bearer, HS256), odnawianym
 * refresh tokenem z ciasteczka httpOnly (osobne ciasteczka i ścieżki dla panelu i kupców). Brak sesji HTTP,
 * brak CORS (frontend na tej samej domenie). Domyślnie wszystko jest zabronione — publiczne ścieżki są wymienione jawnie.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
class SecurityConfig {

    static final String ROLES_CLAIM = "roles";
    /** Rola zaakceptowanego kupca (D23); tokeny kupców nie mają dostępu do panelu, a tokeny panelu — do API kupca. */
    static final String BUYER_ROLE = "BUYER";
    private static final int MIN_SECRET_BYTES = 32;

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, JwtDecoder jwtDecoder, ObjectMapper objectMapper,
                                    BuyerLegalUseCase buyerLegal) throws Exception {
        AuthenticationEntryPoint unauthenticated = (request, response, e) -> {
            response.setHeader("WWW-Authenticate", "Bearer");
            ProblemResponses.write(response, objectMapper, HttpStatus.UNAUTHORIZED, "auth.unauthenticated",
                    "Authentication is required");
        };
        AccessDeniedHandler forbidden = (request, response, e) -> ProblemResponses.write(response, objectMapper,
                HttpStatus.FORBIDDEN, "auth.forbidden", "Access denied");

        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.disable())
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .logout(logout -> logout.disable())
                .requestCache(cache -> cache.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new AuthEndpointCsrfFilter(objectMapper), BearerTokenAuthenticationFilter.class)
                // brama regulaminu (D25) — po uwierzytelnieniu tokenem, przed autoryzacją
                .addFilterAfter(new BuyerTermsGateFilter(buyerLegal, objectMapper), BearerTokenAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(ERROR, FORWARD).permitAll()
                        .requestMatchers("/error").permitAll()
                        // katalog publiczny bez cen i EAN (D23) — te są tylko pod /api/v1/buyer/**
                        .requestMatchers(HttpMethod.GET, "/api/v1/catalog/**", "/api/v1/media/**", "/api/v1/contact/**", "/api/v1/legal/**",
                                "/actuator/health", "/actuator/health/**").permitAll()
                        // metryki dla Grafana Alloy w sieci Dockera; z internetu nieosiągalne — Caddy przekazuje
                        // do backendu wyłącznie /api/* (D29)
                        .requestMatchers(HttpMethod.GET, "/actuator/prometheus").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/analytics/events",
                                "/api/v1/admin/auth/login", "/api/v1/admin/auth/refresh",
                                "/api/v1/admin/auth/logout").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/buyer/auth/register",
                                "/api/v1/buyer/auth/verify-email", "/api/v1/buyer/auth/resend-verification",
                                "/api/v1/buyer/auth/password-reset/request", "/api/v1/buyer/auth/password-reset/confirm",
                                "/api/v1/buyer/auth/login", "/api/v1/buyer/auth/refresh",
                                "/api/v1/buyer/auth/logout").permitAll()
                        .requestMatchers("/api/v1/buyer/**").hasRole(BUYER_ROLE)
                        .requestMatchers("/api/v1/admin/users/**").hasRole("ADMIN")
                        // publikacja zmienia warunki dla wszystkich kupców — tylko ADMIN (D25)
                        .requestMatchers(HttpMethod.POST, "/api/v1/admin/legal/versions/*/publish").hasRole("ADMIN")
                        // treści e-maili (D34): EDITOR tylko czyta i ogląda podgląd; zmiany i wysyłka testowa — ADMIN
                        .requestMatchers(HttpMethod.PUT, "/api/v1/admin/email-templates/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/admin/email-templates/*/*/reset",
                                "/api/v1/admin/email-templates/*/test").hasRole("ADMIN")
                        .requestMatchers("/api/v1/admin/**").hasAnyRole("ADMIN", "EDITOR")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.decoder(jwtDecoder).jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint(unauthenticated)
                        .accessDeniedHandler(forbidden))
                .exceptionHandling(ex -> ex.authenticationEntryPoint(unauthenticated).accessDeniedHandler(forbidden))
                .headers(headers -> headers
                        .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31_536_000))
                        .frameOptions(frame -> frame.deny())
                        .contentTypeOptions(contentType -> { })
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                        .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'none'; frame-ancestors 'none'")));
        return http.build();
    }

    @Bean
    SecretKey jwtSigningKey(JwtProperties properties) {
        String secret = properties.secret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT secret is not configured. Set SHOWROOM_JWT_SECRET to a base64-encoded "
                    + "random value of at least " + MIN_SECRET_BYTES + " bytes (e.g. `openssl rand -base64 48`).");
        }
        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(secret.strip());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("JWT secret (SHOWROOM_JWT_SECRET) must be valid base64", e);
        }
        if (keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT secret (SHOWROOM_JWT_SECRET) must decode to at least "
                    + MIN_SECRET_BYTES + " bytes (256 bits) for HS256, got " + keyBytes.length);
        }
        return new SecretKeySpec(keyBytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSigningKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSigningKey));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtSigningKey, JwtProperties properties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSigningKey).macAlgorithm(MacAlgorithm.HS256).build();
        OAuth2TokenValidator<Jwt> validator = new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(properties.issuer()),
                new JwtClaimValidator<>(JwtClaimNames.EXP, exp -> exp != null),
                new JwtClaimValidator<>(JwtClaimNames.SUB, sub -> sub != null));
        decoder.setJwtValidator(validator);
        return decoder;
    }

    @Bean
    IdentityPolicy identityPolicy(LockoutProperties lockout, JwtProperties jwt) {
        return new IdentityPolicy(new LockoutPolicy(lockout.maxAttempts(), lockout.duration()), jwt.refreshTokenTtl());
    }

    @Bean
    BuyerPolicy buyerPolicy(LockoutProperties lockout, BuyerSecurityProperties buyer) {
        return new BuyerPolicy(new LockoutPolicy(lockout.maxAttempts(), lockout.duration()), buyer.refreshTokenTtl(),
                buyer.emailVerificationTtl(), buyer.passwordResetTtl());
    }

    private static JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName(ROLES_CLAIM);
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }
}
