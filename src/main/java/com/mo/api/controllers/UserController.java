package com.mo.api.controllers;

import java.util.List;
import java.util.Optional;
import java.util.ArrayList;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;

import com.mo.auth.User;
import com.mo.core.dtos.UserDTO;
import com.mo.core.dtos.usersDtos.UpdateEmailRequest;
import com.mo.core.dtos.usersDtos.UpdatePhoneRequest;
import com.mo.core.dtos.usersDtos.UpdateExternalWalletIdRequest;
import com.mo.core.dtos.usersDtos.UpdateLanguageRequest;
import com.mo.core.dtos.usersDtos.SellerNotificationPreferenceDTO;
import com.mo.auth.dto.UserSummaryDto;
import com.mo.core.services.UserService;
import com.mo.core.services.SellerNotificationPreferenceService;
import com.mo.mappers.UserMapper;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class UserController {

    private final UserService userService;
    private final UserMapper userMapper;
    private final SellerNotificationPreferenceService sellerNotificationPreferenceService;

    @GetMapping
    @PreAuthorize("hasRole('ROOT')")
    @Operation(summary = "List users", description = "Return all users as UserDTO objects")
    public List<UserDTO> findAllUsers() {
        List<UserDTO> userDtos = new ArrayList<>();
        Iterable<User> users = userService.findAllUsers();

        users.forEach(user -> userDtos.add(userMapper.toDto(user)));

        return userDtos;
    }

    @PutMapping("/{id}/email")
    @Operation(summary = "Update user email", description = "Update the email address for an existing user")
    public ResponseEntity<?> updateEmail(@PathVariable Long id, @Valid @RequestBody UpdateEmailRequest request,
                                         Authentication authentication) {
        requireSelfOrRoot(id, authentication);
        Optional<User> optionalUser = userService.findById(id);
        if (optionalUser.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("User not found.");
        }

        User user = optionalUser.get();
        user.setEmail(request.getEmail());
        userService.saveUser(user);
        return ResponseEntity.ok(userMapper.toDto(user));
    }

    @PutMapping("/{id}/phone")
    @Operation(summary = "Update user phone", description = "Update the phone number for an existing user")
    public ResponseEntity<?> updatePhoneNumber(@PathVariable Long id, @Valid @RequestBody UpdatePhoneRequest request,
                                                Authentication authentication) {
        requireSelfOrRoot(id, authentication);
        Optional<User> optionalUser = userService.findById(id);
        if (optionalUser.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("User not found.");
        }

        User user = optionalUser.get();
        user.setPhoneNumber(request.getPhoneNumber());
        userService.saveUser(user);
        return ResponseEntity.ok(userMapper.toDto(user));
    }

    @PutMapping("/{id}/external-wallet-id")
    @Operation(summary = "Update user external wallet identifier", description = "Update the external wallet identifier for an existing user")
    public ResponseEntity<?> updateExternalWalletId(@PathVariable Long id, @Valid @RequestBody UpdateExternalWalletIdRequest request,
                                                     Authentication authentication) {
        requireSelfOrRoot(id, authentication);
        Optional<User> optionalUser = userService.findById(id);
        if (optionalUser.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("User not found.");
        }

        User user = optionalUser.get();
        user.setExternalWalletId(request.getExternalWalletId());
        userService.saveUser(user);
        return ResponseEntity.ok(userMapper.toDto(user));
    }

    @PutMapping("/{id}/language")
    @Operation(summary = "Update user preferred language", description = "Update the language tag used for this user's experience")
    public ResponseEntity<?> updateLanguage(@PathVariable Long id, @Valid @RequestBody UpdateLanguageRequest request,
                                             Authentication authentication) {
        requireSelfOrRoot(id, authentication);
        Optional<User> optionalUser = userService.findById(id);
        if (optionalUser.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("User not found.");
        }

        User user = optionalUser.get();
        user.setLanguage(java.util.Locale.forLanguageTag(request.getLanguage().replace('_', '-')).toLanguageTag());
        userService.saveUser(user);

        UserSummaryDto response = new UserSummaryDto();
        response.setId(user.getId());
        response.setEmail(user.getEmail());
        response.setFullName(user.getFullName());
        response.setLanguage(user.getLanguage());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}/seller-notification-preferences")
    @Operation(summary = "Get seller notification preferences")
    public ResponseEntity<SellerNotificationPreferenceDTO> getSellerNotificationPreferences(
            @PathVariable Long id, Authentication authentication) {
        requireSelfOrRoot(id, authentication);
        return ResponseEntity.ok(sellerNotificationPreferenceService.get(id));
    }

    @PutMapping("/{id}/seller-notification-preferences")
    @Operation(summary = "Update seller notification preferences")
    public ResponseEntity<SellerNotificationPreferenceDTO> updateSellerNotificationPreferences(
            @PathVariable Long id,
            @Valid @RequestBody SellerNotificationPreferenceDTO request,
            Authentication authentication) {
        requireSelfOrRoot(id, authentication);
        User user = userService.findById(id).orElseThrow(() ->
                new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        return ResponseEntity.ok(sellerNotificationPreferenceService.update(user, request));
    }

    private void requireSelfOrRoot(Long userId, Authentication authentication) {
        boolean root = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ROOT".equals(authority.getAuthority()));
        User actor = userService.findByEmail(authentication.getName());
        if (!root && (actor == null || !userId.equals(actor.getId()))) {
            throw new AccessDeniedException("Vous ne pouvez modifier que vos propres données");
        }
    }
}
