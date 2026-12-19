package com.mo.core.repositories.jpa;

import com.mo.core.model.organisations.OrganisationBillingInvoice;
import com.mo.core.enums.BillingInvoiceStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface OrganisationBillingInvoiceRepository extends JpaRepository<OrganisationBillingInvoice, Long> {
    List<OrganisationBillingInvoice> findAllByOrderByCreatedAtDesc();
    List<OrganisationBillingInvoice> findByOrganisationIdOrderByCreatedAtDesc(Long organisationId);
    List<OrganisationBillingInvoice> findByStatusAndDueAtBefore(BillingInvoiceStatus status, LocalDateTime before);
}
