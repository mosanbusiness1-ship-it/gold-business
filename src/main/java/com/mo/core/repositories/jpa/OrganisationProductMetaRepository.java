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

    @Query("select count(product) from Organisation organisation join organisation.products product "
            + "where organisation.id = :organisationId and product.enabled = true and ("
            + "not exists (select meta from OrganisationProductMeta meta "
            + "where meta.organisation.id = organisation.id and meta.product.id = product.id) "
            + "or exists (select approvedMeta from OrganisationProductMeta approvedMeta "
            + "where approvedMeta.organisation.id = organisation.id and approvedMeta.product.id = product.id "
            + "and approvedMeta.approvalStatus = :approvedStatus))")
    long countPublishedProducts(@Param("organisationId") Long organisationId,
                                @Param("approvedStatus") com.mo.core.enums.ProductApprovalStatus approvedStatus);
}
