package com.mo.auth;

import com.mo.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthenticationServiceLanguageTest {

    private UserRepository userRepository;
    private AuthenticationService authenticationService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.encode("password")).thenReturn("encoded-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        authenticationService = new AuthenticationService(
            mock(RoleRepository.class),
            userRepository,
            mock(AuthenticationManager.class),
            passwordEncoder);
    }

    @Test
    void signupUsesFrenchWhenLanguageIsOmitted() {
        RegisterUserDto request = new RegisterUserDto();
        request.setEmail("user@example.com");
        request.setPassword("password");

        User user = authenticationService.signup(request);

        assertThat(user.getLanguage()).isEqualTo("fr");
    }

    @Test
    void signupNormalizesProvidedLanguageTag() {
        RegisterUserDto request = new RegisterUserDto();
        request.setEmail("user@example.com");
        request.setPassword("password");
        request.setLanguage("en_us");

        User user = authenticationService.signup(request);

        assertThat(user.getLanguage()).isEqualTo("en-US");
    }
}