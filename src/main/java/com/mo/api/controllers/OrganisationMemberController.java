package com.mo.api.controllers;

import java.util.List;
import java.util.Base64;
import java.util.Map;
import java.util.LinkedHashMap;

import java.util.Set;
import java.util.Date;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.Operation;

import com.mo.auth.JwtService;
import com.mo.auth.User;
import com.mo.core.dtos.AddMemberRequest;
import com.mo.core.dtos.GetOrganisationMemberResponseDTO;
import com.mo.core.dtos.OrganisationInvitationDTO;
import com.mo.core.dtos.UserOrganisationMembershipDTO;
import com.mo.core.enums.MemberType;
import com.mo.core.enums.OrganisationType;
import com.mo.core.model.organisations.Organisation;
import com.mo.core.model.organisations.OrganisationMember;
import com.mo.core.services.OrganisationMembershipService;
import com.mo.core.services.OrganisationService;
import com.mo.core.services.QrCodeGeneratorService;
import com.mo.core.services.OrganisationPolicyService;
import com.mo.core.enums.OrganisationVisibility;

import io.jsonwebtoken.Claims;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/orgmembers")
@RequiredArgsConstructor
public class OrganisationMemberController {

    private final OrganisationMembershipService membershipService;
    private final OrganisationService organisationService;
    private final QrCodeGeneratorService qrCodeGeneratorService;
    private final OrganisationPolicyService policyService;
    
    @PostMapping("/{orgId}/members")
    @Operation(summary = "Add organisation member", description = "Add a user to the organisation with the requested member type and roles")
    public ResponseEntity<OrganisationMember> addMember(
            @PathVariable Long orgId,
            @RequestBody AddMemberRequest request) {
        OrganisationMember membership = membershipService.addMemberToOrganisation(
            orgId,
            request.getUserId(),
            request.getType(),
            request.getRoles()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(membership);
    }
    
    @PutMapping("/{orgId}/members")
    @Operation(summary = "Update member role", description = "Update a member's type in the organisation")
    public ResponseEntity<OrganisationMember> setMemberRole(
            @PathVariable Long orgId,
            @RequestBody AddMemberRequest request) {
        OrganisationMember membership = membershipService.updateMemberType(
            orgId,
            request.getUserId(),
            request.getType()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(membership);
    }
    
    
    @GetMapping("/{orgId}/members/all")
    @Operation(summary = "Get organisation members", description = "Return the member list for the organisation")
    public ResponseEntity<List<GetOrganisationMemberResponseDTO>> getMembers(
            @PathVariable Long orgId,
            @RequestParam(required = false, defaultValue = "10") int limit) {
        List<GetOrganisationMemberResponseDTO> members = membershipService.getOrganisationMembers(orgId);
        // Apply limit to the results
        List<GetOrganisationMemberResponseDTO> limitedMembers = members.stream().limit(limit).toList();
        return ResponseEntity.ok(limitedMembers);
    }

    

    @GetMapping("/{orgId}/members/admins")
    @Operation(summary = "Get organisation admins", description = "Return all administrators for the organisation")
    public ResponseEntity<List<User>> getAdmins(@PathVariable Long orgId) {
        return ResponseEntity.ok(membershipService.getOrganisationAdmins(orgId));
    }

    @GetMapping("/{orgId}/members/full_members")
    @Operation(summary = "Get organisation full members", description = "Return all full members for the organisation")
    public ResponseEntity<List<User>> getfullMembers(@PathVariable Long orgId) {
        return ResponseEntity.ok(membershipService.getOrganisationFullMembers(orgId));
    }
    
    @GetMapping("/me/organisations")
    @Operation(summary = "Get my organisations", description = "Return the organisations of the connected user with their member type")
    public ResponseEntity<List<UserOrganisationMembershipDTO>> getMyOrganisations(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(membershipService.getUserOrganisationsWithMemberType(user.getId()));
    }

    @GetMapping("/me/invitations")
    @Operation(summary = "Get my invitations", description = "Return invitations addressed to the connected user's email")
    public ResponseEntity<List<OrganisationInvitationDTO>> getMyInvitations(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(organisationService.getInvitationsForUser(user.getEmail()));
    }

    @GetMapping("/me/pending-memberships")
    @Operation(summary = "Get my pending membership requests", description = "Return join requests waiting for organisation approval")
    public ResponseEntity<List<Map<String, Object>>> getMyPendingMemberships(@AuthenticationPrincipal User user) {
        List<Map<String, Object>> pending = membershipService.getPendingRequestsForUser(user.getId()).stream()
            .map(member -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("organisationId", member.getOrganisation().getId());
                item.put("organisationName", member.getOrganisation().getName());
                item.put("status", member.getStatus());
                item.put("requestedAt", member.getModifiedAt());
                return item;
            })
            .toList();
        return ResponseEntity.ok(pending);
    }
    
    @GetMapping("/{userId}/community")
    @Operation(summary = "Get user community organisations", description = "Return sales community organisations for the given user")
    public ResponseEntity<List<Organisation>> getUserCommunity(@PathVariable Long userId) {
        return ResponseEntity.ok(membershipService.getUserCommunityOrganisation(userId, OrganisationType.COMMUNITY));
    }
    
    @GetMapping("/{userId}/group")
    @Operation(summary = "Get user group organisations", description = "Return sales group organisations for the given user")
    public ResponseEntity<List<Organisation>> getUserGroup(@PathVariable Long userId) {
        return ResponseEntity.ok(membershipService.getUserGroupOrganisation(userId, OrganisationType.GROUP));
    }
    
    

    // donner un nouveau role à un membre
    @PatchMapping("/{orgId}/members/{userId}/type")
    @Operation(summary = "Patch member type", description = "Update the member type for a specific user in the organisation")
    public ResponseEntity<Void> updateMemberType(
            @PathVariable Long orgId,
            @PathVariable Long userId,
            @RequestParam MemberType type) {
        membershipService.updateMemberType(orgId, userId, type);
        return ResponseEntity.noContent().build();
    }
    
    /**
     * DELETE /api/orgmembers/{orgId}/members/{userId} - Remove a member from the organisation
     */
    @DeleteMapping("/{orgId}/members/{userId}")
    @PreAuthorize("@organisationSecurity.isAdminOfOrganisation(authentication, #orgId)")
    @Operation(summary = "Remove member", description = "Remove a member from the organisation (admin/owner only)")
    public ResponseEntity<?> removeMember(
            @PathVariable Long orgId,
            @PathVariable Long userId) {
        try {
            membershipService.removeMember(orgId, userId);
            return ResponseEntity.ok("Membre supprimé de l'organisation.");
        } catch (EntityNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    @PostMapping("/{orgId}/invite")
    @Operation(summary = "Generate organisation invitation", description = "Generate a signed invitation link for a user to join an organisation with an optional role")
    public ResponseEntity<Map<String, String>> generateOrganisationInvitation(
            @PathVariable Long orgId,
            @RequestParam String email,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String role) {
        MemberType memberType;
        
        try {
            memberType = role == null || role.isBlank() ? MemberType.FULL_MEMBER : MemberType.valueOf(role.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Rôle invalide. Valeurs autorisées : ADMIN, FULL_MEMBER, CONTRIBUTOR, GUEST, EXTERNAL, SELLER, BUYER.");
        }
        String token = organisationService.generateInvitationToken(orgId, user.getId(), email, memberType);
        String invitationLink = "http://localhost:3000/invitations/accept?token=" + token;
        return ResponseEntity.ok(Map.of("token", token, "invitationLink", invitationLink));
    }
    
    
    @GetMapping("/{orgId}/invite/qr")
    @Operation(summary = "Generate invitation QR code", description = "Generate an invitation QR code for joining the organisation")
    public ResponseEntity<Map<String, String>> generateInvitationQrCode(
            @PathVariable("orgId") Long organisationId,
            @RequestParam String email,
            @AuthenticationPrincipal User user) throws Exception {

        String token = organisationService.generateInvitationToken(organisationId, user.getId(), email);
        String invitationLink = "http://localhost:3000/invitations/accept?token=" + token;

        // Générer le QR code à partir du lien
        byte[] qrCodeBytes = qrCodeGeneratorService.generateQrCode(invitationLink, 300, 300);
        String base64QrCode = Base64.getEncoder().encodeToString(qrCodeBytes);

        return ResponseEntity.ok(Map.of(
            "base64QrCode", base64QrCode,
            "invitationLink", invitationLink
        ));
    }

    
    // joindre une organisation public ou demander une adhesion à une org privée
    @PostMapping("/join")
    @Operation(summary = "Join organisation", description = "Join an organisation either by invitation token (private) or by organisationId for public/protected orgs")
    public ResponseEntity<?> joinOrganisation(
            @RequestParam(required = false) String token,
            @RequestParam(required = false) Long organisationId,
            @AuthenticationPrincipal User user) {

        // If a token is provided, treat this as an invitation acceptance (used for PRIVATE orgs)
        if (token != null && !token.isBlank()) {
            try {
                Organisation invitedOrganisation = organisationService.getOrganisationByInvitationToken(token);
                policyService.ensureRequiredTermsAccepted(invitedOrganisation.getId(), user.getId());
                organisationService.acceptInvitationToken(token, user.getId());
                return ResponseEntity.ok("Invitation acceptée. Vous avez rejoint l'organisation.");
            } catch (IllegalArgumentException | EntityNotFoundException | IllegalStateException e) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
            } catch (Exception e) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Erreur lors du traitement de l'invitation.");
            }
        }

        // Otherwise require an organisationId to join public/protected orgs
        if (organisationId == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Provide either an invitation token or organisationId.");
        }

        Organisation org = organisationService.findById(organisationId);
        policyService.ensureRequiredTermsAccepted(org.getId(), user.getId());

        // Only PUBLIC organisations can be joined without an invitation.
        // PROTECTED and PRIVATE require an invitation/token.
        if (org.getVisibility() == OrganisationVisibility.PRIVATE || org.getVisibility() == OrganisationVisibility.PROTECTED) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Joining this organisation requires an invitation token.");
        }

        if (membershipService.isMember(user.getId(), organisationId)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("Already a member.");
        }

        if (org.isRequiresApproval()) {
            membershipService.createPendingRequest(user.getId(), organisationId);
            return ResponseEntity.ok("Join request submitted for approval.");
        }

        // Directly add member for public or protected orgs (no token)
        membershipService.addMemberToOrganisation(organisationId, user.getId(), MemberType.FULL_MEMBER, Set.of());
        return ResponseEntity.ok("You have joined the organisation.");
    }

    
    
    // approuver un adhesion par un ADMIN
    @PutMapping("/{organisationId}/approve")
    @PreAuthorize("@organisationSecurity.isAdminOfOrganisation(authentication, #organisationId)")
    @Operation(summary = "Approve join request", description = "Approve a pending organisation join request")
    public ResponseEntity<?> approveJoinRequest(
            @PathVariable Long organisationId,
            @RequestParam Long userId
    ) {
        boolean approved = membershipService.approvePendingRequest(userId, organisationId);
        
        if (approved) {
            return ResponseEntity.ok("User has been approved and added to the organisation.");
        } else {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                                 .body("Pending request not found or already approved.");
        }
    }
    

    
    // accepter une invitation consiste à integrer l'organisation directement sans besoin d'aprobation
    @PostMapping("/accept-invitation")
    @Operation(summary = "Accept invitation", description = "Accept an invitation token and join the organisation")
    public ResponseEntity<?> acceptInvitation(@RequestParam String token, @AuthenticationPrincipal User user) {
        Organisation invitedOrganisation = organisationService.getOrganisationByInvitationToken(token);
        policyService.ensureRequiredTermsAccepted(invitedOrganisation.getId(), user.getId());
        organisationService.acceptInvitationToken(token, user.getId());
        return ResponseEntity.ok("Invitation acceptée. Vous avez rejoint l'organisation.");
    }

    // rejeter une demande d'adhésion
    @PostMapping("/memberships/{membershipId}/reject")
    @Operation(summary = "Reject membership request", description = "Reject a pending membership request for an organisation")
    public ResponseEntity<?> rejectMembershipRequest(@PathVariable Long membershipId, @AuthenticationPrincipal User user) {
        membershipService.rejectRequest(membershipId, user.getId());
        return ResponseEntity.ok("Demande d'adhésion rejetée.");
    }

    @GetMapping("/{orgId}/invitations")
    @PreAuthorize("@organisationSecurity.isAdminOfOrganisation(authentication, #orgId)")
    @Operation(summary = "List organisation invitations", description = "Return all invitations sent for an organisation")
    public ResponseEntity<List<OrganisationInvitationDTO>> getOrganisationInvitations(@PathVariable Long orgId) {
        return ResponseEntity.ok(organisationService.getOrganisationInvitations(orgId));
    }

    @DeleteMapping("/{orgId}/invitations/{invitationId}")
    @PreAuthorize("@organisationSecurity.isAdminOfOrganisation(authentication, #orgId)")
    @Operation(summary = "Revoke invitation", description = "Revoke a pending invitation for an organisation")
    public ResponseEntity<?> revokeInvitation(@PathVariable Long orgId, @PathVariable Long invitationId) {
        try {
            organisationService.revokeInvitation(orgId, invitationId);
            return ResponseEntity.ok("Invitation révoquée.");
        } catch (EntityNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }
}
