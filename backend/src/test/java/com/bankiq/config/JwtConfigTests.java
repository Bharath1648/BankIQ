package com.bankiq.config;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Set;

import com.bankiq.security.JwtService;
import com.bankiq.user.enums.Role;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtConfigTests {

    private static final Instant NOW = Instant.parse("2026-12-02T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final SecureRandom RANDOM = new SecureRandom();
    private final JwtConfig config = new JwtConfig();
    private final JwtProperties properties = new JwtProperties(
            Base64.getEncoder().encodeToString(randomBytes(32)), "bankiq", "bankiq-api", Duration.ofMinutes(15));
    private final JwtEncoder encoder = config.jwtEncoder(config.jwtSigningKey(properties));
    private final JwtDecoder decoder = config.jwtDecoder(config.jwtSigningKey(properties), properties, CLOCK);
    private final JwtService jwtService = new JwtService(encoder, properties, CLOCK);

    @Test
    void issuesAndVerifiesOnlyTheExpectedClaims() {
        var response = jwtService.issueAccessToken(42L, Role.EMPLOYEE);
        var jwt = decoder.decode(response.accessToken());
        assertEquals("HS256", jwt.getHeaders().get("alg"));
        assertEquals("42", jwt.getSubject());
        assertEquals("bankiq", jwt.getClaimAsString("iss"));
        assertEquals(List.of("bankiq-api"), jwt.getAudience());
        assertEquals("EMPLOYEE", jwt.getClaimAsString("role"));
        assertEquals(NOW, jwt.getIssuedAt());
        assertEquals(NOW.plusSeconds(900), jwt.getExpiresAt());
        assertEquals(Set.of("sub", "iss", "aud", "iat", "exp", "role"), jwt.getClaims().keySet());
        assertEquals(900L, response.expiresIn());
        assertEquals("Bearer", response.tokenType());
        assertFalse(properties.toString().contains(properties.secret()));
    }

    @Test
    void rejectsExpiredTokensIncludingAtTheExactExpiryInstant() {
        assertInvalid(sign(claims().issuedAt(NOW.minusSeconds(901)).expiresAt(NOW.minusSeconds(1))));
        assertInvalid(sign(claims().issuedAt(NOW.minusSeconds(900)).expiresAt(NOW)));
    }

    @Test
    void enforcesNotBeforeWithZeroClockSkewWhenPresent() {
        assertInvalid(sign(claims().notBefore(NOW.plusSeconds(1))));
        assertEquals("42", decoder.decode(sign(claims().notBefore(NOW))).getSubject());
    }

    @Test
    void rejectsPayloadAndSignatureTampering() {
        String[] parts = sign(claims()).split("\\.");
        String payload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                "{\"sub\":\"43\"}".getBytes(StandardCharsets.UTF_8));
        assertInvalid(parts[0] + "." + payload + "." + parts[2]);
        String signature = (parts[2].startsWith("A") ? "B" : "A") + parts[2].substring(1);
        assertInvalid(parts[0] + "." + parts[1] + "." + signature);
    }

    @Test
    void rejectsTokensSignedWithAnotherKey() {
        var other = config.jwtEncoder(new SecretKeySpec(randomBytes(32), "HmacSHA256"));
        assertInvalid(sign(other, MacAlgorithm.HS256, claims()));
    }

    @Test
    void rejectsMissingOrIncorrectIssuerAndAudience() {
        assertInvalid(sign(claims().issuer("another-issuer")));
        assertInvalid(sign(claims().claims(values -> values.remove("iss"))));
        assertInvalid(sign(claims().audience(List.of("another-api"))));
        assertInvalid(sign(claims().claims(values -> values.remove("aud"))));
    }

    @Test
    void rejectsMissingExpiration() {
        assertInvalid(sign(claims().claims(values -> values.remove("exp"))));
    }

    @ParameterizedTest
    @NullSource
    @EmptySource
    @ValueSource(strings = {"0", "-1", "+1", "01", "abc", "9223372036854775808"})
    void rejectsMissingOrInvalidSubject(String subject) {
        assertInvalid(sign(claims().claims(values -> {
            if (subject == null) {
                values.remove("sub");
            } else {
                values.put("sub", subject);
            }
        })));
    }

    @Test
    void rejectsUnsignedTokensAndUnexpectedAlgorithms() {
        byte[] key = randomBytes(48);
        var sameKeyProperties = new JwtProperties(Base64.getEncoder().encodeToString(key),
                properties.issuer(), properties.audience(), properties.expiration());
        var hs256Decoder = config.jwtDecoder(config.jwtSigningKey(sameKeyProperties), sameKeyProperties, CLOCK);
        var hs384 = NimbusJwtEncoder.withSecretKey(new SecretKeySpec(key, "HmacSHA384"))
                .algorithm(MacAlgorithm.HS384).build();
        String unexpectedAlgorithm = sign(hs384, MacAlgorithm.HS384, claims());
        assertThrows(JwtException.class, () -> hs256Decoder.decode(unexpectedAlgorithm));
        String noneHeader = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8));
        assertInvalid(noneHeader + "." + sign(claims()).split("\\.")[1] + ".");
    }

    @Test
    void createsEncoderAndDecoderBeansWithValidConfiguration() {
        contextRunner().withPropertyValues("bankiq.jwt.secret=" + properties.secret()).run(context -> {
            assertNotNull(context.getBean(JwtEncoder.class));
            assertNotNull(context.getBean(JwtDecoder.class));
        });
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {" ", "%%invalid%%"})
    void failsStartupWithMissingBlankOrMalformedSecret(String secret) {
        var runner = contextRunner();
        if (secret != null) {
            runner = runner.withPropertyValues("bankiq.jwt.secret=" + secret);
        }
        runner.run(context -> assertNotNull(context.getStartupFailure()));
    }

    @Test
    void failsStartupWithAnInsufficientSigningKey() {
        String shortSecret = Base64.getEncoder().encodeToString(randomBytes(31));
        contextRunner().withPropertyValues("bankiq.jwt.secret=" + shortSecret).run(context ->
                assertNotNull(context.getStartupFailure()));
    }

    private ApplicationContextRunner contextRunner() {
        return new ApplicationContextRunner().withUserConfiguration(JwtConfig.class)
                .withPropertyValues("bankiq.jwt.issuer=bankiq", "bankiq.jwt.audience=bankiq-api",
                        "bankiq.jwt.expiration=15m");
    }

    private JwtClaimsSet.Builder claims() {
        return JwtClaimsSet.builder().subject("42").issuer("bankiq").audience(List.of("bankiq-api"))
                .issuedAt(NOW).expiresAt(NOW.plusSeconds(900));
    }

    private String sign(JwtClaimsSet.Builder claims) {
        return sign(encoder, MacAlgorithm.HS256, claims);
    }

    private static String sign(JwtEncoder encoder, MacAlgorithm algorithm, JwtClaimsSet.Builder claims) {
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(algorithm).build(), claims.build()))
                .getTokenValue();
    }

    private void assertInvalid(String token) {
        assertThrows(JwtException.class, () -> decoder.decode(token));
    }

    private static byte[] randomBytes(int length) {
        byte[] bytes = new byte[length];
        RANDOM.nextBytes(bytes);
        return bytes;
    }
}
