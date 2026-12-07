package com.mo.core.repositories.jpa;

import com.mo.core.model.organisations.OrganisationBenefit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrganisationBenefitRepository extends JpaRepository<OrganisationBenefit, Long> {
    List<OrganisationBenefit> findByOrganisationId(Long organisationId);
    List<OrganisationBenefit> findByOrganisationIdAndEnabledTrue(Long organisationId);
}
