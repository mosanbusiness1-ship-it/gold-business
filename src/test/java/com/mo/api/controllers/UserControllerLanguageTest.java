package com.mo.api.controllers;

import com.mo.auth.User;
import com.mo.auth.dto.UserSummaryDto;
import com.mo.core.dtos.usersDtos.UpdateLanguageRequest;
import com.mo.core.services.SellerNotificationPreferenceService;
import com.mo.core.services.UserService;
import com.mo.mappers.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UserControllerLanguageTest {

    private UserService userService;
    private UserController controller;

    @BeforeEach
    void setUp() {
        userService = mock(UserService.class);
        controller = new UserController(
            userService,
            mock(UserMapper.class),
            mock(SellerNotificationPreferenceService.class)
        );
    }

    @Test
    void updateLanguageSavesNormalizedLanguageForSelf() {
        User user = User.builder().id(12L).email("user@example.com").fullName("Test User").build();
        when(userService.findByEmail("user@example.com")).thenReturn(user);
        when(userService.findById(12L)).thenReturn(Optional.of(user));
        when(userService.saveUser(user)).thenReturn(user);
        Authentication authentication = mock(Authentication.class);
        when(authentication.getName()).thenReturn("user@example.com");

        UpdateLanguageRequest request = new UpdateLanguageRequest();
        request.setLanguage("en_us");

        ResponseEntity<?> response = controller.updateLanguage(12L, request, authentication);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(user.getLanguage()).isEqualTo("en-US");
        assertThat(((UserSummaryDto) response.getBody()).getLanguage()).isEqualTo("en-US");
    }

    @Test
    void updateLanguageRejectsAnotherUsersAccount() {
        User actor = User.builder().id(12L).email("user@example.com").build();
        when(userService.findByEmail("user@example.com")).thenReturn(actor);
        Authentication authentication = mock(Authentication.class);
        when(authentication.getName()).thenReturn("user@example.com");

        UpdateLanguageRequest request = new UpdateLanguageRequest();
        request.setLanguage("en-US");

        assertThatThrownBy(() -> controller.updateLanguage(99L, request, authentication))
            .isInstanceOf(AccessDeniedException.class);
    }
}
