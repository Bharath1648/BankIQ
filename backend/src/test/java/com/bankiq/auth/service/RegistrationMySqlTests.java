package com.bankiq.auth.service;

import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.bankiq.audit.entity.AuditLog;
import com.bankiq.audit.repository.AuditLogRepository;
import com.bankiq.auth.dto.RegisterRequest;
import com.bankiq.common.exception.DuplicateResourceException;
import com.bankiq.customer.entity.Customer;
import com.bankiq.customer.repository.CustomerRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;

@SpringBootTest
@ActiveProfiles("test")
@Import(RegistrationMySqlTests.DatabaseGuard.class)
@EnabledIfEnvironmentVariable(named = "TEST_DB_USERNAME", matches = ".+")
class RegistrationMySqlTests {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String SAMPLE_PASSWORD = "fictional registration sample";

    @Autowired AuthService registration;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate transactions;
    @MockitoSpyBean CustomerRepository customers;
    @MockitoSpyBean AuditLogRepository audits;
    @MockitoSpyBean PasswordEncoder encoder;

    private static final List<String> EXPECTED_TABLES = List.of(
            "accounts", "audit_logs", "customers", "employees", "flyway_schema_history",
            "fraud_alerts", "kyc_records", "loan_repayments", "loans", "notifications", "service_requests",
            "transactions", "users");

    private final List<String> ownedEmails = new ArrayList<>();

    @DynamicPropertySource
    static void signingKey(DynamicPropertyRegistry registry) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String key = Base64.getEncoder().encodeToString(bytes);
        registry.add("bankiq.jwt.secret", () -> key);
    }

    @BeforeAll
    static void verifyNoPreexistingBusinessData(@Autowired JdbcTemplate jdbc) {
        assertEquals("bankiq_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        for (String table : EXPECTED_TABLES) {
            if (!"flyway_schema_history".equals(table)) {
                assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Long.class),
                        "Unexpected existing data in " + table);
            }
        }
    }

    @BeforeEach
    void verifyDatabase() {
        assertEquals("bankiq_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }

    @AfterEach
    void removeOwnedFixtures() {
        if (ownedEmails.isEmpty()) {
            return;
        }
        verifyDatabase();
        transactions.executeWithoutResult(transaction -> {
            for (String email : ownedEmails) {
                jdbc.update("DELETE FROM audit_logs WHERE user_id IN (SELECT id FROM users WHERE email = ?)", email);
                jdbc.update("DELETE FROM customers WHERE user_id IN (SELECT id FROM users WHERE email = ?)", email);
                jdbc.update("DELETE FROM users WHERE email = ?", email);
            }
        });
    }

    @Test
    void verifiesMigrationsAndAllExpectedTables() {
        assertEquals(List.of("1", "2", "3", "4", "5", "6"), jdbc.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success = 1 ORDER BY installed_rank", String.class));
        assertEquals(EXPECTED_TABLES, jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE() ORDER BY table_name",
                String.class));
    }

    @Test
    void persistsNormalizedUserProfileAndAuditWithoutAccountsOrKyc() {
        var request = request(newEmail(), newPhone());
        var response = registration.register(request);
        Long customerId = jdbc.queryForObject("SELECT id FROM customers WHERE user_id = ?", Long.class,
                response.userId());

        assertEquals(request.email(), jdbc.queryForObject("SELECT email FROM users WHERE id = ?", String.class,
                response.userId()));
        assertEquals("CUSTOMER", jdbc.queryForObject("SELECT role FROM users WHERE id = ?", String.class,
                response.userId()));
        assertEquals("ACTIVE", jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class,
                response.userId()));
        String hash = jdbc.queryForObject("SELECT password_hash FROM users WHERE id = ?", String.class,
                response.userId());
        assertTrue(hash != null && hash.startsWith("$2") && encoder.matches(SAMPLE_PASSWORD, hash));
        assertEquals(request.phone(), jdbc.queryForObject("SELECT phone FROM customers WHERE id = ?", String.class,
                customerId));
        assertNull(jdbc.queryForObject("SELECT occupation FROM customers WHERE id = ?", String.class, customerId));
        assertNull(jdbc.queryForObject("SELECT monthly_income FROM customers WHERE id = ?", java.math.BigDecimal.class,
                customerId));
        assertEquals(1L, count("""
                SELECT COUNT(*) FROM audit_logs WHERE user_id = ? AND entity_type = 'CUSTOMER' AND entity_id = ?
                    AND action = 'CUSTOMER_REGISTERED' AND JSON_UNQUOTE(JSON_EXTRACT(details, '$.outcome')) = 'SUCCESS'
                    AND created_at IS NOT NULL
                """, response.userId(), customerId));
        assertEquals(0L, count("SELECT COUNT(*) FROM accounts WHERE customer_id = ?", customerId));
        assertEquals(0L, count("SELECT COUNT(*) FROM kyc_records WHERE customer_id = ?", customerId));
    }

    @Test
    void rejectsDuplicateEmailAndPhone() {
        String email = newEmail();
        String phone = newPhone();
        registration.register(request(email, phone));
        assertThrows(DuplicateResourceException.class, () -> registration.register(request(email, newPhone())));
        String differentEmail = newEmail();
        assertThrows(DuplicateResourceException.class, () -> registration.register(request(differentEmail, phone)));
        assertAbsent(differentEmail);
        assertEquals(1L, count("SELECT COUNT(*) FROM customers WHERE phone = ?", phone));
    }

    @Test
    void rollsBackUserWhenCustomerPersistenceFails() {
        String email = newEmail();
        String phone = newPhone();
        var failure = new DataIntegrityViolationException("Simulated customer persistence failure");
        doThrow(failure).when(customers).saveAndFlush(any(Customer.class));
        assertThrows(DataIntegrityViolationException.class, () -> registration.register(request(email, phone)));
        assertAbsent(email);
        assertEquals(0L, count("SELECT COUNT(*) FROM customers WHERE phone = ?", phone));
    }

    @Test
    void rollsBackUserAndCustomerWhenAuditPersistenceFails() {
        String email = newEmail();
        String phone = newPhone();
        long before = registrationAuditCount();
        doThrow(new DataIntegrityViolationException("Simulated audit persistence failure"))
                .when(audits).save(any(AuditLog.class));
        assertThrows(DataIntegrityViolationException.class, () -> registration.register(request(email, phone)));
        assertAbsent(email);
        assertEquals(0L, count("SELECT COUNT(*) FROM customers WHERE phone = ?", phone));
        assertEquals(before, registrationAuditCount());
    }

    @Test
    void concurrentDuplicateEmailCommitsOneCompleteRegistration() throws Exception {
        String email = newEmail();
        String firstPhone = newPhone();
        String secondPhone = newPhone();
        long before = registrationAuditCount();
        assertOneWinner(request(email, firstPhone), request(email, secondPhone));
        assertEquals(1L, count("SELECT COUNT(*) FROM users WHERE email = ?", email));
        assertEquals(1L, count("SELECT COUNT(*) FROM customers WHERE phone IN (?, ?)", firstPhone, secondPhone));
        assertEquals(before + 1, registrationAuditCount());
    }

    @Test
    void concurrentDuplicatePhoneDoesNotLeaveAnOrphanUser() throws Exception {
        String phone = newPhone();
        String firstEmail = newEmail();
        String secondEmail = newEmail();
        long before = registrationAuditCount();
        assertOneWinner(request(firstEmail, phone), request(secondEmail, phone));
        assertEquals(1L, count("SELECT COUNT(*) FROM users WHERE email IN (?, ?)", firstEmail, secondEmail));
        assertEquals(1L, count("""
                SELECT COUNT(*) FROM customers c JOIN users u ON c.user_id = u.id
                WHERE c.phone = ? AND u.email IN (?, ?)
                """, phone, firstEmail, secondEmail));
        assertEquals(before + 1, registrationAuditCount());
    }

    private void assertOneWinner(RegisterRequest first, RegisterRequest second) throws Exception {
        var prechecksCompleted = new CyclicBarrier(2);
        doAnswer(invocation -> {
            // Each service transaction has completed both duplicate prechecks before either can insert.
            prechecksCompleted.await(10, TimeUnit.SECONDS);
            return invocation.callRealMethod();
        }).when(encoder).encode(any(CharSequence.class));

        var executor = Executors.newFixedThreadPool(2);
        try {
            var results = executor.invokeAll(List.of(attempt(first), attempt(second)), 20, TimeUnit.SECONDS);
            assertEquals(1, (results.get(0).get() ? 1 : 0) + (results.get(1).get() ? 1 : 0));
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS), "Registration workers did not stop");
        }
    }

    private Callable<Boolean> attempt(RegisterRequest request) {
        return () -> {
            try {
                registration.register(request);
                return true;
            } catch (DuplicateResourceException expected) {
                return false;
            }
        };
    }

    private long registrationAuditCount() {
        return count("SELECT COUNT(*) FROM audit_logs WHERE action = 'CUSTOMER_REGISTERED'");
    }

    private long count(String sql, Object... parameters) {
        return jdbc.queryForObject(sql, Long.class, parameters);
    }

    private void assertAbsent(String email) {
        assertEquals(0L, count("SELECT COUNT(*) FROM users WHERE email = ?", email));
    }

    private String newEmail() {
        String email = "bankiq-it-" + UUID.randomUUID() + "@example.com";
        ownedEmails.add(email);
        return email;
    }

    private String newPhone() {
        return String.format(Locale.ROOT, "9%09d", RANDOM.nextInt(1_000_000_000));
    }

    private static RegisterRequest request(String email, String phone) {
        return new RegisterRequest("Demo", "Customer", " " + email.toUpperCase(Locale.ROOT) + " ",
                "+91-" + phone, SAMPLE_PASSWORD, LocalDate.of(2000, 5, 15), "Demo Address", null, null);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class DatabaseGuard {

        @Bean
        FlywayMigrationStrategy guardedTestMigration() {
            return flyway -> {
                try (Connection connection = flyway.getConfiguration().getDataSource().getConnection()) {
                    requireIsolatedDatabaseAndGrants(connection);
                    requireExpectedSchema(connection);
                } catch (SQLException exception) {
                    throw new IllegalStateException("Could not verify the isolated MySQL datasource.");
                }
                flyway.migrate();
            };
        }

        private static void requireExpectedSchema(Connection connection) throws SQLException {
            try (var statement = connection.createStatement();
                    var tables = statement.executeQuery("""
                            SELECT table_name, table_type FROM information_schema.tables
                            WHERE table_schema = DATABASE() ORDER BY table_name
                            """)) {
                var existing = new ArrayList<String>();
                while (tables.next()) {
                    if (!"BASE TABLE".equals(tables.getString(2))) {
                        throw new IllegalStateException("Unexpected object in the integration test schema.");
                    }
                    existing.add(tables.getString(1));
                }
                if (!existing.isEmpty() && !EXPECTED_TABLES.equals(existing)) {
                    throw new IllegalStateException("Unexpected table set in the integration test schema.");
                }
            }
            try (var statement = connection.createStatement();
                    var tables = statement.executeQuery("""
                            SELECT COUNT(*) FROM information_schema.tables
                            WHERE table_schema = DATABASE() AND table_name = 'flyway_schema_history'
                            """)) {
                if (tables.next() && tables.getInt(1) == 1) {
                    try (var historyStatement = connection.createStatement();
                            var history = historyStatement.executeQuery(
                                    "SELECT version, success FROM flyway_schema_history ORDER BY installed_rank")) {
                        for (int version = 1; version <= 6; version++) {
                            if (!history.next() || !Integer.toString(version).equals(history.getString(1))
                                    || !history.getBoolean(2)) {
                                throw new IllegalStateException("Unexpected integration test migration history.");
                            }
                        }
                        if (history.next()) {
                            throw new IllegalStateException("Unexpected integration test migration history.");
                        }
                    }
                }
            }
        }

        private static void requireIsolatedDatabaseAndGrants(Connection connection) throws SQLException {
            try (var statement = connection.createStatement()) {
                try (var database = statement.executeQuery("SELECT DATABASE()")) {
                    if (!database.next() || !"bankiq_test".equals(database.getString(1))) {
                        throw new IllegalStateException("Integration tests require the bankiq_test database.");
                    }
                }
                boolean schemaGrantFound = false;
                try (var grants = statement.executeQuery("SHOW GRANTS FOR CURRENT_USER()")) {
                    while (grants.next()) {
                        String grant = grants.getString(1);
                        if (grant.matches("GRANT USAGE ON \\*\\.\\* TO .*") && !grant.contains("WITH GRANT OPTION")) {
                            continue;
                        }
                        if (grant.startsWith("GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, REFERENCES ON `bankiq\\_test`.* TO ")
                                && !grant.contains("WITH GRANT OPTION")) {
                            schemaGrantFound = true;
                        } else {
                            throw new IllegalStateException("Unexpected grant on the test account.");
                        }
                    }
                }
                if (!schemaGrantFound) {
                    throw new IllegalStateException("Restricted bankiq_test schema grant was not found.");
                }
            }
        }
    }
}
