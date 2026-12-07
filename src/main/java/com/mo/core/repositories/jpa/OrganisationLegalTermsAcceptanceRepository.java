package com.mo.core.repositories.jpa;

import com.mo.core.model.organisations.OrganisationLegalTermsAcceptance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OrganisationLegalTermsAcceptanceRepository extends JpaRepository<OrganisationLegalTermsAcceptance, Long> {
    Optional<OrganisationLegalTermsAcceptance> findByTermsIdAndUserIdAndAcceptedVersion(Long termsId, Long userId, int acceptedVersion);

    void deleteByTermsId(Long termsId);
}
