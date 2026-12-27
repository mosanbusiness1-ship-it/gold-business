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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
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
        when(userService.saveUser(user)).thenReturn(user);

        UpdateLanguageRequest request = new UpdateLanguageRequest();
        request.setLanguage("en_us");

        ResponseEntity<?> response = controller.updateLanguage(user, request);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(user.getLanguage()).isEqualTo("en-US");
        assertThat(((UserSummaryDto) response.getBody()).getLanguage()).isEqualTo("en-US");
        verify(userService).saveUser(user);
    }
}
