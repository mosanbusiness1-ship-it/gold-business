package com.mo.core.repositories.jpa;

import com.mo.core.model.orders.BusinessOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BusinessOrderRepository extends JpaRepository<BusinessOrder, Long> {
    List<BusinessOrder> findByBuyerIdOrderByCreatedAtDesc(Long buyerId);
    List<BusinessOrder> findBySellerIdOrderByCreatedAtDesc(Long sellerId);
    List<BusinessOrder> findByOrganisationIdOrderByCreatedAtDesc(Long organisationId);
}
