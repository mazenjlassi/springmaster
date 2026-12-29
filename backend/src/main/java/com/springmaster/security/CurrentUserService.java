package com.springmaster.security;

import com.springmaster.entity.Role;
import com.springmaster.entity.User;
import com.springmaster.enums.RoleName;
import com.springmaster.exception.ResourceNotFoundException;
import com.springmaster.repository.RoleRepository;
import com.springmaster.repository.UserRepository;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Resolves the acting user for personal data endpoints.
 *
 * <p>Before JWT authentication is introduced (Phase 5), anonymous calls fall back to a lazily
 * provisioned local development user named {@code demo}. Once authentication is active, the
 * authenticated principal name is used instead.
 */
@Service
public class CurrentUserService {

    public static final String DEV_USERNAME = "demo";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public CurrentUserService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public Long getCurrentUserId() {
        String username = resolveUsername();
        return userRepository.findByUsername(username)
                .map(User::getId)
                .orElseGet(() -> {
                    if (!DEV_USERNAME.equals(username)) {
                        throw new ResourceNotFoundException("User", username);
                    }
                    return provisionDevUser().getId();
                });
    }

    private String resolveUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return DEV_USERNAME;
        }
        String name = authentication.getName();
        return name == null || name.isBlank() ? DEV_USERNAME : name;
    }

    private User provisionDevUser() {
        Role userRole = roleRepository.findByName(RoleName.ROLE_USER)
                .orElseGet(() -> roleRepository.save(Role.builder().name(RoleName.ROLE_USER).build()));
        User user = User.builder()
                .username(DEV_USERNAME)
                .email("demo@springmaster.local")
                .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                .enabled(true)
                .roles(new HashSet<>(Set.of(userRole)))
                .build();
        return userRepository.save(user);
    }
}
