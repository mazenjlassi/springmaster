package com.springmaster.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.springmaster.entity.Role;
import com.springmaster.entity.User;
import com.springmaster.enums.RoleName;
import com.springmaster.exception.ResourceNotFoundException;
import com.springmaster.repository.RoleRepository;
import com.springmaster.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class CurrentUserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private CurrentUserService currentUserService;

    @BeforeEach
    void setUp() {
        currentUserService = new CurrentUserService(userRepository, roleRepository, passwordEncoder);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void anonymousCallerResolvesToExistingDemoUser() {
        when(userRepository.findByUsername("demo"))
                .thenReturn(Optional.of(User.builder().id(5L).username("demo").build()));

        Long userId = currentUserService.getCurrentUserId();

        assertThat(userId).isEqualTo(5L);
        verify(userRepository, never()).save(any());
        verify(roleRepository, never()).findByName(any());
    }

    @Test
    void anonymousCallerProvisionsDemoUserWhenMissing() {
        when(userRepository.findByUsername("demo")).thenReturn(Optional.empty());
        when(roleRepository.findByName(RoleName.ROLE_USER)).thenReturn(Optional.empty());
        Role savedRole = Role.builder().id(2L).name(RoleName.ROLE_USER).build();
        when(roleRepository.save(any(Role.class))).thenReturn(savedRole);
        when(passwordEncoder.encode(anyString())).thenReturn("encoded-random");
        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> {
                    User user = invocation.getArgument(0);
                    user.setId(9L);
                    return user;
                });

        Long userId = currentUserService.getCurrentUserId();

        assertThat(userId).isEqualTo(9L);
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User created = captor.getValue();
        assertThat(created.getUsername()).isEqualTo("demo");
        assertThat(created.getEmail()).isEqualTo("demo@springmaster.local");
        assertThat(created.getPassword()).isEqualTo("encoded-random");
        assertThat(created.isEnabled()).isTrue();
        assertThat(created.getRoles()).containsExactly(savedRole);
        verify(roleRepository).save(any(Role.class));
    }

    @Test
    void anonymousCallerReusesExistingUserRole() {
        Role userRole = Role.builder().id(2L).name(RoleName.ROLE_USER).build();
        when(userRepository.findByUsername("demo")).thenReturn(Optional.empty());
        when(roleRepository.findByName(RoleName.ROLE_USER)).thenReturn(Optional.of(userRole));
        when(passwordEncoder.encode(anyString())).thenReturn("encoded-random");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(3L);
            return user;
        });

        Long userId = currentUserService.getCurrentUserId();

        assertThat(userId).isEqualTo(3L);
        verify(roleRepository, never()).save(any());
    }

    @Test
    void authenticatedPrincipalResolvesByUsername() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "alice", "n/a", List.of(new SimpleGrantedAuthority("ROLE_USER"))));
        when(userRepository.findByUsername("alice"))
                .thenReturn(Optional.of(User.builder().id(7L).username("alice").build()));

        Long userId = currentUserService.getCurrentUserId();

        assertThat(userId).isEqualTo(7L);
        verify(userRepository, never()).save(any());
    }

    @Test
    void authenticatedPrincipalWithoutLocalUserIsNotFoundInsteadOfProvisioned() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "ghost", "n/a", Set.of(new SimpleGrantedAuthority("ROLE_USER"))));
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> currentUserService.getCurrentUserId())
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("User not found: ghost");
        verify(userRepository, never()).save(any());
    }
}
