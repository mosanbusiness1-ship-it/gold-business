package com.mo.api.controllers;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.JsonNode;
import com.mo.auth.User;
import com.mo.core.dtos.UserOrganisationMembershipDTO;
import com.mo.core.dtos.OrganisationInvitationDTO;
import com.mo.core.model.auctions.Auction;
import com.mo.core.model.needs.AbstractUserNeed;
import com.mo.core.services.AuctionService;
import com.mo.core.services.OrganisationMembershipService;
import com.mo.core.services.OrganisationService;
import com.mo.core.services.ProductService;
import com.mo.core.services.UserNeedService;
import com.mo.mappers.productsMappers.ProductMapperJackson;
import com.mo.mappers.needMappers.NeedMapperJackson;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final OrganisationMembershipService membershipService;
    private final OrganisationService organisationService;
    private final UserNeedService needService;
    private final ProductService productService;
    private final AuctionService auctionService;
    private final ProductMapperJackson productMapper;
    private final NeedMapperJackson needMapper;

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> getMyDashboard(@AuthenticationPrincipal User user) {
        List<UserOrganisationMembershipDTO> organisations =
            membershipService.getUserOrganisationsWithMemberType(user.getId());

        List<JsonNode> needs = needService.getNeedsByUserId(user.getId()).stream()
            .map(needMapper::mapToDto)
            .toList();
        List<JsonNode> products = productService.getProductsByOwnerId(user.getId()).stream()
            .map(productMapper::mapToDto)
            .toList();
        List<Map<String, Object>> auctions = auctionService.findByNeedOwnerId(user.getId()).stream()
            .map(auction -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", auction.getId());
                item.put("startedAt", auction.getStartedAt());
                item.put("endAt", auction.getEndAt());
                item.put("isActived", auction.isActived());
                item.put("need", auction.getNeed() != null ? needMapper.mapToDto(auction.getNeed()) : null);
                item.put("technicalSheet", auction.getTechnicalSheet());
                return item;
            })
            .toList();
        List<OrganisationInvitationDTO> invitations =
            organisationService.getInvitationsForUser(user.getEmail());

        List<Map<String, Object>> pendingMemberships =
            membershipService.getPendingRequestsForUser(user.getId()).stream()
                .map(member -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("organisationId", member.getOrganisation().getId());
                    item.put("organisationName", member.getOrganisation().getName());
                    item.put("status", member.getStatus());
                    item.put("requestedAt", member.getModifiedAt());
                    return item;
                })
                .toList();

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("userId", user.getId());
        response.put("email", user.getEmail());
        response.put("fullName", user.getFullName());
        response.put("organisations", organisations);
        response.put("invitations", invitations);
        response.put("pendingMemberships", pendingMemberships);
        response.put("needs", needs);
        response.put("products", products);
        response.put("auctions", auctions);
        return ResponseEntity.ok(response);
    }
}
