package com.mo.core.repositories.jpa;

import com.mo.core.model.orders.BusinessOrder;
import com.mo.core.enums.BillingFrequency;
import com.mo.core.enums.OrderStatus;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.time.LocalDateTime;

@Repository
public interface BusinessOrderRepository extends JpaRepository<BusinessOrder, Long> {
    List<BusinessOrder> findByBuyerIdOrderByCreatedAtDesc(Long buyerId);
    List<BusinessOrder> findBySellerIdOrderByCreatedAtDesc(Long sellerId);
    List<BusinessOrder> findByOrganisationIdOrderByCreatedAtDesc(Long organisationId);

    @Query("SELECT o FROM BusinessOrder o JOIN FETCH o.organisation WHERE o.status = :status " +
            "AND o.paidAt >= :from AND o.paidAt < :to AND o.platformCommissionAmount IS NOT NULL " +
            "ORDER BY o.paidAt")
    List<BusinessOrder> findBilledPaidOrdersBetween(@Param("status") OrderStatus status,
                                                     @Param("from") LocalDateTime from,
                                                     @Param("to") LocalDateTime to);

    @Query("SELECT o FROM BusinessOrder o WHERE o.status = :status AND o.platformBillingFrequency = :frequency " +
            "AND o.platformCommissionAmount IS NOT NULL AND o.paidAt < :before " +
            "AND NOT EXISTS (SELECT line.id FROM OrganisationBillingInvoiceLine line WHERE line.order = o)")
    List<BusinessOrder> findUnbilledPaidOrders(@Param("status") OrderStatus status,
                                                @Param("frequency") BillingFrequency frequency,
                                                @Param("before") LocalDateTime before);
}
