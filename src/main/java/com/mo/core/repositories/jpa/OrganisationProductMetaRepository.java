package com.mo.core.repositories.jpa;

import java.util.Optional;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mo.core.model.organisations.OrganisationProductMeta;
import com.mo.core.model.organisations.OrganisationProductMetaId;

@Repository
public interface OrganisationProductMetaRepository extends JpaRepository<OrganisationProductMeta, OrganisationProductMetaId> {
    Optional<OrganisationProductMeta> findByIdOrganisationIdAndIdProductId(Long organisationId, Long productId);

    List<OrganisationProductMeta> findByIdProductIdAndCertifiedTrueOrderByOrganisationNameAsc(Long productId);

    boolean existsByIdProductIdAndCertifiedTrue(Long productId);

    long countByIdOrganisationIdAndApprovalStatus(Long organisationId, com.mo.core.enums.ProductApprovalStatus approvalStatus);

    @Query(value = "select count(distinct p.id) "
            + "from organisation o "
            + "join organisation_product op on op.organisation_id = o.id "
            + "join abstract_product p on p.id = op.product_id "
            + "left join organisation_product_meta meta "
            + "on meta.organisation_id = o.id and meta.product_id = p.id "
            + "where o.id = :organisationId and p.enabled = true "
            + "and (meta.product_id is null or meta.approval_status = :approvedStatus)", nativeQuery = true)
    long countPublishedProducts(@Param("organisationId") Long organisationId,
                                @Param("approvedStatus") com.mo.core.enums.ProductApprovalStatus approvedStatus);
}
