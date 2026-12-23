package com.bankiq.security;

import com.bankiq.user.enums.Role;
import com.bankiq.user.enums.UserStatus;
import com.bankiq.user.repository.UserRepository;
import org.springframework.dao.DataAccessException;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class JwtUserValidator {

    private final UserRepository users;

    public JwtUserValidator(UserRepository users) {
        this.users = users;
    }

    /** Call with the JWT returned by the configured decoder after signature and claim checks. */
    public CurrentUser validate(Jwt verifiedJwt) {
        long userId = Long.parseLong(verifiedJwt.getSubject());
        try {
            return users.findById(userId)
                    .filter(user -> user.getStatus() == UserStatus.ACTIVE && user.getRole() != null)
                    .map(user -> new CurrentUser(userId, user.getRole()))
                    .orElseThrow(() -> new BadJwtException("Token user is unavailable."));
        } catch (DataAccessException exception) {
            throw new BadJwtException("Token user is unavailable.");
        }
    }

    public record CurrentUser(long id, Role role) {
    }
}
