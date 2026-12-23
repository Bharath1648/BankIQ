package com.bankiq.security;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;

import com.bankiq.config.JwtConfig;
import com.bankiq.config.PasswordConfig;
import com.bankiq.config.SecurityConfig;
import com.bankiq.user.entity.User;
import com.bankiq.user.enums.Role;
import com.bankiq.user.enums.UserStatus;
import com.bankiq.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SecurityConfigTests.Routes.class)
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Import({SecurityConfig.class, PasswordConfig.class, JwtConfig.class, JwtService.class, JwtUserValidator.class,
        CurrentUserJwtConverter.class, CustomUserDetailsService.class, CustomAuthenticationEntryPoint.class,
        CustomAccessDeniedHandler.class, SecurityConfigTests.Routes.class})
class SecurityConfigTests {

    private static final long USER_ID = 42L;
    private static final String EMAIL = "demo@example.com";
    private static final String PASSWORD = "fictional test phrase";
    private static final String ME = "/api/v1/auth/me";
    private static final String CUSTOMER = "/api/v1/customer/sample";
    private static final String EMPLOYEE = "/api/v1/employee/sample";
    private static final String ADMIN = "/api/v1/admin/sample";

    @Autowired MockMvc mvc;
    @Autowired JwtService jwtService;
    @Autowired AuthenticationManager authenticationManager;
    @Autowired PasswordEncoder encoder;
    @MockitoBean UserRepository users;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        String secret = Base64.getEncoder().encodeToString(bytes);
        registry.add("bankiq.jwt.secret", () -> secret);
        registry.add("bankiq.security.allowed-origins", () -> "http://localhost:5173");
    }

    @Test
    void onlyPostIsPublicForRegistrationAndLogin() throws Exception {
        for (String path : new String[]{"/api/v1/auth/register", "/api/v1/auth/login"}) {
            mvc.perform(post(path)).andExpect(status().isOk());
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
        }
        verifyNoInteractions(users);
    }

    @Test
    void missingBearerReturnsStructured401() throws Exception {
        mvc.perform(get(ME)).andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.timestamp").exists()).andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized")).andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.path").value(ME));
        verifyNoInteractions(users);
    }

    @Test
    void invalidBearerIsRejectedBeforeDatabaseLookup() throws Exception {
        mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, "Bearer malformed-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\""))
                .andExpect(jsonPath("$.message").value("Authentication is required or invalid."));
        verifyNoInteractions(users);
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void allowsOnlyTheCurrentRoleRoutes(Role role) throws Exception {
        givenUser(role, UserStatus.ACTIVE);
        String authorization = bearer(role);
        for (Role routeRole : Role.values()) {
            String path = "/api/v1/" + routeRole.name().toLowerCase(java.util.Locale.ROOT) + "/sample";
            mvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, authorization))
                    .andExpect(status().is(role == routeRole ? 200 : 403));
        }
    }

    @Test
    void staleElevatedRoleUsesCurrentDatabaseAuthoritiesAndReturnsStructured403() throws Exception {
        givenUser(Role.CUSTOMER, UserStatus.ACTIVE);
        mvc.perform(get(ADMIN).header(HttpHeaders.AUTHORIZATION, bearer(Role.ADMIN)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(403)).andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value("Access denied.")).andExpect(jsonPath("$.path").value(ADMIN));
        verify(users).findById(USER_ID);
        verifyNoMoreInteractions(users);
    }

    @ParameterizedTest
    @EnumSource(value = UserStatus.class, names = {"INACTIVE", "LOCKED"})
    void disabledUsersCannotReuseBearerTokens(UserStatus state) throws Exception {
        givenUser(Role.CUSTOMER, state);
        mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, bearer(Role.CUSTOMER)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deletedUserCannotReuseBearerToken() throws Exception {
        mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, bearer(Role.CUSTOMER)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unknownRoutesAndMethodProtectedRoutesAreDenied() throws Exception {
        givenUser(Role.CUSTOMER, UserStatus.ACTIVE);
        String authorization = bearer(Role.CUSTOMER);
        mvc.perform(get("/unknown").header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/customer/method").header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isForbidden());
    }

    @Test
    void bearerAuthenticationDoesNotCreateOrPersistASession() throws Exception {
        givenUser(Role.CUSTOMER, UserStatus.ACTIVE);
        var authenticated = mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, bearer(Role.CUSTOMER)))
                .andExpect(status().isOk()).andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE)).andReturn();
        assertNull(authenticated.getRequest().getSession(false));
        mvc.perform(get(ME)).andExpect(status().isUnauthorized());
    }

    @Test
    void corsPreflightAllowsConfiguredOriginWithoutCredentials() throws Exception {
        mvc.perform(options(ME).header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
        verifyNoInteractions(users);
    }

    @Test
    void corsRejectsUnconfiguredOrigin() throws Exception {
        mvc.perform(options(ME).header(HttpHeaders.ORIGIN, "https://unconfigured.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isForbidden()).andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        verifyNoInteractions(users);
    }

    @Test
    void passwordProviderUsesNormalizedEmailAndErasesCredentials() {
        givenPasswordUser(UserStatus.ACTIVE);
        var authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(" DEMO@EXAMPLE.COM ", PASSWORD));
        assertEquals(EMAIL, authentication.getName());
        assertNull(authentication.getCredentials());
    }

    @Test
    void passwordProviderUsesGenericFailuresForUnknownInvalidAndDisabledLogins() {
        assertBadCredentials(PASSWORD);
        givenPasswordUser(UserStatus.ACTIVE);
        assertBadCredentials(PASSWORD + "!");
        givenPasswordUser(UserStatus.INACTIVE);
        assertBadCredentials(PASSWORD);
        givenPasswordUser(UserStatus.LOCKED);
        assertBadCredentials(PASSWORD);
    }

    private void assertBadCredentials(String password) {
        assertThrows(BadCredentialsException.class, () -> authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(EMAIL, password)));
    }

    private void givenPasswordUser(UserStatus state) {
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(new User(EMAIL, encoder.encode(PASSWORD), Role.CUSTOMER, state)));
    }

    private void givenUser(Role role, UserStatus state) {
        when(users.findById(USER_ID)).thenReturn(Optional.of(new User(EMAIL, "unused", role, state)));
    }

    private String bearer(Role role) {
        return "Bearer " + jwtService.issueAccessToken(USER_ID, role).accessToken();
    }

    @RestController
    static class Routes {

        @PostMapping({"/api/v1/auth/register", "/api/v1/auth/login"})
        void publicRoute() {
        }

        @GetMapping({ME, CUSTOMER, EMPLOYEE, ADMIN, "/unknown"})
        void protectedRoute() {
        }

        @GetMapping("/api/v1/customer/method")
        @PreAuthorize("hasRole('ADMIN')")
        void methodProtected() {
        }
    }
}
