package com.mo.core.repositories.jpa;

import com.mo.core.model.organisations.OrganisationLegalTerms;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrganisationLegalTermsRepository extends JpaRepository<OrganisationLegalTerms, Long> {
    List<OrganisationLegalTerms> findByOrganisationIdAndEnabledTrue(Long organisationId);
    List<OrganisationLegalTerms> findByOrganisationId(Long organisationId);
}
