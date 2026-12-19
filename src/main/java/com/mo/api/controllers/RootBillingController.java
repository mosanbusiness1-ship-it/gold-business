package com.mo.api.controllers;

import com.mo.core.dtos.billing.BillingConfigurationRequest;
import com.mo.core.dtos.billing.BillingConfigurationResponse;
import com.mo.core.dtos.billing.BillingInvoiceResponse;
import com.mo.core.dtos.billing.BillingInvoiceStatusRequest;
import com.mo.core.dtos.billing.BillingTransactionResponse;
import com.mo.core.services.OrganisationBillingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/root/billing")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ROOT')")
public class RootBillingController {
    private final OrganisationBillingService billingService;

    @GetMapping("/configurations")
    public List<BillingConfigurationResponse> getConfigurations() {
        return billingService.getConfigurations();
    }

    @PutMapping("/organisations/{organisationId}/configuration")
    public BillingConfigurationResponse saveConfiguration(@PathVariable Long organisationId,
                                                            @Valid @RequestBody BillingConfigurationRequest request) {
        return billingService.saveConfiguration(organisationId, request);
    }

    @GetMapping("/transactions")
    public List<BillingTransactionResponse> getTransactions(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return billingService.getTransactions(from, to);
    }

    @GetMapping("/invoices")
    public List<BillingInvoiceResponse> getInvoices() {
        return billingService.getInvoices();
    }

    @GetMapping("/invoices/{invoiceId}")
    public BillingInvoiceResponse getInvoice(@PathVariable Long invoiceId) {
        return billingService.getInvoice(invoiceId);
    }

    @PutMapping("/invoices/{invoiceId}/status")
    public BillingInvoiceResponse updateInvoiceStatus(@PathVariable Long invoiceId,
                                                       @Valid @RequestBody BillingInvoiceStatusRequest request) {
        return billingService.updateInvoiceStatus(invoiceId, request.getStatus());
    }
}
