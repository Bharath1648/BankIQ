package com.bankiq.security;

import java.nio.charset.StandardCharsets;

import com.bankiq.config.PasswordConfig;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordEncoderTests {

    private static final String SAMPLE = "fictional sample phrase";
    private static AnnotationConfigApplicationContext context;
    private static PasswordEncoder encoder;

    @BeforeAll
    static void startContext() {
        context = new AnnotationConfigApplicationContext(PasswordConfig.class);
        encoder = context.getBean(PasswordEncoder.class);
    }

    @AfterAll
    static void closeContext() {
        context.close();
    }

    @Test
    void registersOneBcryptEncoderBean() {
        assertEquals(1, context.getBeanNamesForType(PasswordEncoder.class).length);
        assertInstanceOf(BCryptPasswordEncoder.class, encoder);
    }

    @Test
    void encodesAsBcryptWithCostTwelveWithinColumnLimit() {
        String hash = encoder.encode(SAMPLE);
        assertFalse(hash.equals(SAMPLE));
        assertTrue(hash.matches("\\$2[aby]\\$12\\$[./A-Za-z0-9]{53}"));
        assertTrue(hash.length() <= 255);
    }

    @Test
    void matchesCorrectPasswordAndRejectsIncorrectPassword() {
        String hash = encoder.encode(SAMPLE);
        assertTrue(encoder.matches(SAMPLE, hash));
        assertFalse(encoder.matches(SAMPLE + "!", hash));
    }

    @Test
    void usesIndependentSaltsForTheSamePassword() {
        String first = encoder.encode(SAMPLE);
        String second = encoder.encode(SAMPLE);
        assertFalse(first.equals(second));
        assertTrue(encoder.matches(SAMPLE, first));
        assertTrue(encoder.matches(SAMPLE, second));
    }

    @Test
    void preservesLeadingAndTrailingSpaces() {
        String spaced = " " + SAMPLE + " ";
        String hash = encoder.encode(spaced);
        assertTrue(encoder.matches(spaced, hash));
        assertFalse(encoder.matches(SAMPLE + " ", hash));
        assertFalse(encoder.matches(" " + SAMPLE, hash));
    }

    @Test
    void preservesUnicodeWithoutNormalization() {
        String composed = SAMPLE + "\u00e9";
        String decomposed = SAMPLE + "e\u0301";
        String hash = encoder.encode(composed);
        assertTrue(encoder.matches(composed, hash));
        assertFalse(encoder.matches(decomposed, hash));
    }

    @Test
    void supportsExactlySeventyTwoUtf8Bytes() {
        String prefix = new String(Character.toChars(0x1F600)).repeat(17);
        String boundary = prefix + "abcd";
        assertEquals(72, boundary.getBytes(StandardCharsets.UTF_8).length);
        String hash = encoder.encode(boundary);
        assertTrue(encoder.matches(boundary, hash));
        assertFalse(encoder.matches(prefix + "abce", hash));
    }
}
