package com.bankiq.security;

import com.bankiq.auth.validation.AuthInputNormalizer;
import com.bankiq.user.enums.UserStatus;
import com.bankiq.user.repository.UserRepository;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository users;

    public CustomUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        return users.findByEmail(AuthInputNormalizer.email(email))
                .map(user -> User.withUsername(user.getEmail())
                        .password(user.getPasswordHash())
                        .roles(user.getRole().name())
                        .disabled(user.getStatus() == UserStatus.INACTIVE)
                        .accountLocked(user.getStatus() == UserStatus.LOCKED)
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials."));
    }
}
