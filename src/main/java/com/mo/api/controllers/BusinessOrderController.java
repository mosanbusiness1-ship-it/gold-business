package com.mo.api.controllers;

import com.mo.auth.User;
import com.mo.core.dtos.orders.*;
import com.mo.core.enums.PaymentPartyType;
import com.mo.core.model.orders.BusinessOrder;
import com.mo.core.services.BusinessOrderService;
import com.mo.core.services.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class BusinessOrderController {
    private final BusinessOrderService orderService;
    private final UserService userService;

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<OrderResponse> createOrder(@Valid @RequestBody CreateOrderRequest request,
                                                      Principal principal) {
        User buyer = userService.findByEmail(principal.getName());
        BusinessOrder order = orderService.createOrder(buyer.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.toResponse(order));
    }

    @PostMapping("/{orderId}/payment")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<OrderResponse> markPaymentReceived(@PathVariable Long orderId, Principal principal) {
        User buyer = userService.findByEmail(principal.getName());
        return ResponseEntity.ok(orderService.toResponse(orderService.markPaymentReceived(orderId, buyer.getId())));
    }

    @PostMapping("/{orderId}/payment-confirm/seller")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<OrderResponse> confirmSellerPayment(@PathVariable Long orderId,
                                                               @RequestBody(required = false) PaymentActionRequest request,
                                                               Principal principal) {
        User actor = userService.findByEmail(principal.getName());
        String reason = request == null ? null : request.getReason();
        return ResponseEntity.ok(orderService.toResponse(
                orderService.confirmPayment(orderId, actor.getId(), PaymentPartyType.SELLER, reason)));
    }

    @PostMapping("/{orderId}/payment-confirm/organisation")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<OrderResponse> confirmOrganisationPayment(@PathVariable Long orderId,
                                                                     @RequestBody(required = false) PaymentActionRequest request,
                                                                     Principal principal) {
        User actor = userService.findByEmail(principal.getName());
        String reason = request == null ? null : request.getReason();
        return ResponseEntity.ok(orderService.toResponse(
                orderService.confirmPayment(orderId, actor.getId(), PaymentPartyType.ORGANISATION, reason)));
    }

    @PostMapping("/{orderId}/payment-reject/seller")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<OrderResponse> rejectSellerPayment(@PathVariable Long orderId,
                                                              @RequestBody(required = false) PaymentActionRequest request,
                                                              Principal principal) {
        User actor = userService.findByEmail(principal.getName());
        String reason = request == null ? null : request.getReason();
        return ResponseEntity.ok(orderService.toResponse(
                orderService.rejectPayment(orderId, actor.getId(), PaymentPartyType.SELLER, reason)));
    }

    @PostMapping("/{orderId}/payment-reject/organisation")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<OrderResponse> rejectOrganisationPayment(@PathVariable Long orderId,
                                                                    @RequestBody(required = false) PaymentActionRequest request,
                                                                    Principal principal) {
        User actor = userService.findByEmail(principal.getName());
        String reason = request == null ? null : request.getReason();
        return ResponseEntity.ok(orderService.toResponse(
                orderService.rejectPayment(orderId, actor.getId(), PaymentPartyType.ORGANISATION, reason)));
    }

    @PostMapping("/{orderId}/cancel")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<OrderResponse> cancelOrder(@PathVariable Long orderId,
                                                     @RequestBody(required = false) PaymentActionRequest request,
                                                     Principal principal) {
        User buyer = userService.findByEmail(principal.getName());
        String reason = request == null ? null : request.getReason();
        return ResponseEntity.ok(orderService.toResponse(orderService.cancelOrder(orderId, buyer.getId(), reason)));
    }

    @GetMapping("/{orderId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<OrderResponse> getOrder(@PathVariable Long orderId, Principal principal) {
        User actor = userService.findByEmail(principal.getName());
        return ResponseEntity.ok(orderService.toResponse(orderService.getOrder(orderId, actor.getId())));
    }

    @GetMapping("/buyer")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<OrderResponse>> getBuyerOrders(Principal principal) {
        User buyer = userService.findByEmail(principal.getName());
        return ResponseEntity.ok(orderService.getBuyerOrders(buyer.getId()).stream()
                .map(orderService::toResponse).toList());
    }

    @GetMapping("/seller")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<OrderResponse>> getSellerOrders(Principal principal) {
        User seller = userService.findByEmail(principal.getName());
        return ResponseEntity.ok(orderService.getSellerOrders(seller.getId()).stream()
                .map(orderService::toResponse).toList());
    }

    @GetMapping("/organisation/{organisationId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<OrderResponse>> getOrganisationOrders(@PathVariable Long organisationId,
                                                                      Principal principal) {
        User actor = userService.findByEmail(principal.getName());
        return ResponseEntity.ok(orderService.getOrganisationOrders(organisationId, actor.getId()).stream()
                .map(orderService::toResponse).toList());
    }
}
