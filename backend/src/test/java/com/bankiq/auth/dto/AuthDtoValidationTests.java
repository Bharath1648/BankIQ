package com.bankiq.auth.dto;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import com.bankiq.user.enums.Role;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthDtoValidationTests {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);
    private static final LocalDate ADULT = TODAY.minusYears(25);
    private static final String VALID_PASSWORD = "sample only password";
    private static final ValidatorFactory FACTORY = Validation.byDefaultProvider()
            .configure()
            .clockProvider(() -> Clock.fixed(Instant.parse("2026-12-02T00:00:00Z"), ZoneOffset.UTC))
            .buildValidatorFactory();
    private static final Validator VALIDATOR = FACTORY.getValidator();

    @AfterAll
    static void closeValidatorFactory() {
        FACTORY.close();
    }

    @Test
    void validRegistrationNormalizesOnlyNonCredentialFields() {
        var request = new RegisterRequest(" Demo ", " Customer ", " DEMO@EXAMPLE.COM ", " +91-9000000001 ",
                " " + VALID_PASSWORD + " ", ADULT, " Demo Address ", " Student ", new BigDecimal("25.50"));

        assertValid(request);
        assertEquals("Demo", request.firstName());
        assertEquals("Customer", request.lastName());
        assertEquals("demo@example.com", request.email());
        assertEquals("9000000001", request.phone());
        assertEquals("Demo Address", request.address());
        assertEquals("Student", request.occupation());
        assertEquals(" " + VALID_PASSWORD + " ", request.password());
    }

    @Test
    void blankRequiredFieldsAreRejected() {
        var request = new RegisterRequest(" ", "", " ", " ", " ", ADULT, " ", null, null);
        for (String field : new String[]{"firstName", "lastName", "email", "phone", "password", "address"}) {
            assertInvalidField(request, field);
        }
    }

    @Test
    void invalidEmailAndOversizedProfileFieldsAreRejected() {
        var request = new RegisterRequest("a".repeat(101), "b".repeat(101), "broken-email", "9000000001",
                VALID_PASSWORD, ADULT, "a".repeat(501), "b".repeat(121), null);
        for (String field : new String[]{"firstName", "lastName", "email", "address", "occupation"}) {
            assertInvalidField(request, field);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"9000000001", "09000000001", "+919000000001", "+91 9000000001", "+91-9000000001"})
    void supportedPhonesNormalizeToTenDigits(String phone) {
        var request = registration(phone, VALID_PASSWORD, ADULT, null);
        assertValid(request);
        assertEquals("9000000001", request.phone());
    }

    @ParameterizedTest
    @ValueSource(strings = {"5000000001", "+44 9000000001", "900000001", "90000 00001", "+9109000000001"})
    void invalidPhonesAreRejected(String phone) {
        assertInvalidField(registration(phone, VALID_PASSWORD, ADULT, null), "phone");
    }

    @Test
    void passwordMinimumAndAsciiByteLimitAreEnforced() {
        assertInvalidField(registration("9000000001", "a".repeat(11), ADULT, null), "password");
        assertValid(registration("9000000001", "a".repeat(12), ADULT, null));
        assertValid(registration("9000000001", "a".repeat(72), ADULT, null));
        assertInvalidField(registration("9000000001", "a".repeat(73), ADULT, null), "password");
    }

    @Test
    void unicodePasswordUsesCodePointsForMinimumAndUtf8BytesForMaximum() {
        String emoji = new String(Character.toChars(0x1F600));
        assertInvalidField(registration("9000000001", emoji.repeat(11), ADULT, null), "password");
        String boundary = emoji.repeat(18);
        assertValid(registration("9000000001", boundary, ADULT, null));
        assertInvalidField(registration("9000000001", boundary + "a", ADULT, null), "password");
        assertValid(new LoginRequest("demo@example.com", boundary));
        assertInvalidField(new LoginRequest("demo@example.com", boundary + "a"), "password");
        assertInvalidField(new LoginRequest("demo@example.com", "broken" + (char) 0xD800), "password");
    }

    @Test
    void registrationRequiresAnAdultOnTheUtcDate() {
        for (LocalDate invalidDate : new LocalDate[]{null, TODAY, TODAY.plusDays(1),
                TODAY.minusYears(18).plusDays(1), LocalDate.of(999, 12, 31)}) {
            assertInvalidField(registration("9000000001", VALID_PASSWORD, invalidDate, null), "dateOfBirth");
        }
        assertValid(registration("9000000001", VALID_PASSWORD, TODAY.minusYears(18), null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-0.01", "100000000000000000.00", "0.001"})
    void incomeMustFitDatabasePrecisionAndBeNonNegative(String income) {
        assertInvalidField(registration("9000000001", VALID_PASSWORD, ADULT, new BigDecimal(income)),
                "monthlyIncome");
    }

    @Test
    void occupationAndIncomeAreOptionalAndMaximumIncomeIsAccepted() {
        var optional = registration("9000000001", VALID_PASSWORD, ADULT, null);
        assertValid(optional);
        assertNull(optional.occupation());
        assertNull(optional.monthlyIncome());
        assertValid(registration("9000000001", VALID_PASSWORD, ADULT, new BigDecimal("99999999999999999.99")));
    }

    @Test
    void loginAllowsShortLegacyPasswordsAndPreservesWhitespace() {
        var login = new LoginRequest(" DEMO@EXAMPLE.COM ", " a ");
        assertValid(login);
        assertEquals("demo@example.com", login.email());
        assertEquals(" a ", login.password());
        assertInvalidField(new LoginRequest("bad-email", "a"), "email");
        assertInvalidField(new LoginRequest("a".repeat(248) + "@example.com", "a"), "email");
        assertInvalidField(new LoginRequest("demo@example.com", ""), "password");
        assertInvalidField(new LoginRequest("demo@example.com", null), "password");
    }

    @Test
    void credentialBearingDtosRedactLogsAndRequestPasswordsAreWriteOnly() {
        String sampleToken = "sample-output-token";
        var registration = registration("9000000001", VALID_PASSWORD, ADULT, null);
        var login = new LoginRequest(registration.email(), VALID_PASSWORD);
        var auth = new AuthResponse(sampleToken, "Bearer", 900, 1L, Role.CUSTOMER);
        assertFalse(registration.toString().contains(VALID_PASSWORD));
        assertFalse(login.toString().contains(VALID_PASSWORD));
        assertFalse(auth.toString().contains(sampleToken));

        var mapper = JsonMapper.builder().build();
        assertFalse(mapper.writeValueAsString(registration).contains("password"));
        assertFalse(mapper.writeValueAsString(login).contains("password"));
        assertEquals(login, mapper.readValue(
                """
                {"email":"demo@example.com","password":"sample only password"}
                """, LoginRequest.class));
        assertTrue(mapper.writeValueAsString(auth).contains(sampleToken));
    }

    private static RegisterRequest registration(String phone, String password, LocalDate date, BigDecimal income) {
        return new RegisterRequest("Demo", "Customer", "demo@example.com", phone, password, date,
                "Demo Address", null, income);
    }

    private static void assertValid(Object request) {
        assertTrue(VALIDATOR.validate(request).isEmpty());
    }

    private static void assertInvalidField(Object request, String field) {
        assertTrue(VALIDATOR.validate(request).stream()
                .anyMatch(violation -> violation.getPropertyPath().toString().equals(field)), field);
    }
}
