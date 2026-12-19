package com.mo.core.repositories.jpa;

import com.mo.core.model.organisations.OrganisationBillingInvoiceLine;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrganisationBillingInvoiceLineRepository extends JpaRepository<OrganisationBillingInvoiceLine, Long> {
    boolean existsByOrderId(Long orderId);
}
