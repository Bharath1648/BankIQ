package com.bankiq.security;

import java.io.IOException;
import java.time.Clock;

import com.bankiq.common.exception.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class CustomAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper mapper;
    private final Clock clock;

    public CustomAuthenticationEntryPoint(ObjectMapper mapper, Clock clock) {
        this.mapper = mapper;
        this.clock = clock;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException failure)
            throws IOException {
        String challenge = "Bearer";
        if (failure instanceof OAuth2AuthenticationException oauthFailure) {
            String code = "invalid_request".equals(oauthFailure.getError().getErrorCode())
                    ? "invalid_request" : "invalid_token";
            challenge += " error=\"" + code + "\"";
        }
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, challenge);
        writeError(request, response, HttpStatus.UNAUTHORIZED, "Authentication is required or invalid.");
    }

    void writeError(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String message)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), new ErrorResponse(
                clock.instant(), status.value(), status.getReasonPhrase(), message, request.getRequestURI()));
    }
}
