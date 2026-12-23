package com.bankiq.auth.controller;

import java.time.Clock;

import com.bankiq.auth.dto.RegisterRequest;
import com.bankiq.auth.dto.RegisterResponse;
import com.bankiq.auth.service.AuthService;
import com.bankiq.common.exception.DuplicateResourceException;
import com.bankiq.common.exception.GlobalExceptionHandler;
import com.bankiq.config.JwtConfig;
import com.bankiq.config.PasswordConfig;
import com.bankiq.config.SecurityConfig;
import com.bankiq.security.CurrentUserJwtConverter;
import com.bankiq.security.CustomAccessDeniedHandler;
import com.bankiq.security.CustomAuthenticationEntryPoint;
import com.bankiq.security.CustomUserDetailsService;
import com.bankiq.security.JwtUserValidator;
import com.bankiq.user.repository.UserRepository;
import com.bankiq.user.enums.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import({AuthController.class, GlobalExceptionHandler.class, JwtConfig.class, PasswordConfig.class, SecurityConfig.class,
        CurrentUserJwtConverter.class, CustomAccessDeniedHandler.class, CustomAuthenticationEntryPoint.class,
        CustomUserDetailsService.class, JwtUserValidator.class})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class AuthControllerTests {

    private static final String PATH = "/api/v1/auth/register";
    private static final String VALID_FIELDS = """
            "firstName":"Demo","lastName":"Customer","email":" CUSTOMER@EXAMPLE.COM ",
            "phone":"+91 9000000001","password":"sample-only password","dateOfBirth":"2000-05-15",
            "address":"Demo Address"
            """;

    @Autowired MockMvc mvc;
    @MockitoBean AuthService service;
    @MockitoBean Clock clock;
    @MockitoBean UserRepository users;

    @Test
    void validRequestReturnsCreatedAndOnlyPublicFields() throws Exception {
        stubSuccess();
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{" + VALID_FIELDS + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Customer registered successfully"))
                .andExpect(jsonPath("$.userId").value(101))
                .andExpect(jsonPath("$.email").value("customer@example.com"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "EMPLOYEE"})
    void extraPrivilegedFieldsCannotInfluenceRegistration(String attemptedRole) throws Exception {
        stubSuccess();
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
                        .content("{" + VALID_FIELDS + ",\"role\":\"" + attemptedRole + "\",\"userId\":999}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.userId").value(101));
    }

    @Test
    void invalidRequestReturnsSafe400() throws Exception {
        mockTime();
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
                        .content("{" + VALID_FIELDS.replace("sample-only password", "too-short") + "}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Request validation failed."))
                .andExpect(jsonPath("$.path").value(PATH));
        verifyNoInteractions(service);
    }

    @Test
    void malformedJsonReturnsSafe400() throws Exception {
        mockTime();
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Malformed JSON request."));
        verifyNoInteractions(service);
    }

    @Test
    void duplicateRequestReturnsGeneric409() throws Exception {
        mockTime();
        when(service.register(any(RegisterRequest.class))).thenThrow(new DuplicateResourceException());
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{" + VALID_FIELDS + "}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Registration conflicts with an existing email or phone number."));
    }

    @Test
    void unexpectedFailuresReturnSafe500() throws Exception {
        mockTime();
        when(service.register(any(RegisterRequest.class))).thenThrow(new IllegalStateException("Internal test detail"));
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{" + VALID_FIELDS + "}"))
                .andExpect(status().isInternalServerError()).andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred."));
    }

    private void mockTime() {
        when(clock.instant()).thenReturn(java.time.Instant.parse("2026-12-02T00:00:00Z"));
    }

    private void stubSuccess() {
        when(service.register(any(RegisterRequest.class))).thenAnswer(invocation -> {
            RegisterRequest request = invocation.getArgument(0);
            return new RegisterResponse("Customer registered successfully", 101L, request.email(), Role.CUSTOMER);
        });
    }
}
