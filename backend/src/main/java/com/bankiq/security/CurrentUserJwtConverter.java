package com.bankiq.security;

import java.util.List;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class CurrentUserJwtConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final JwtUserValidator users;

    public CurrentUserJwtConverter(JwtUserValidator users) {
        this.users = users;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        try {
            var currentUser = users.validate(jwt);
            return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority(
                    "ROLE_" + currentUser.role().name())), Long.toString(currentUser.id()));
        } catch (BadJwtException failure) {
            throw new InvalidBearerTokenException("Invalid bearer token.");
        }
    }
}
