package com.mo.core.repositories.jpa;

import com.mo.core.model.organisations.OrganisationBillingConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface OrganisationBillingConfigurationRepository extends JpaRepository<OrganisationBillingConfiguration, Long> {
    Optional<OrganisationBillingConfiguration> findFirstByOrganisationIdAndEffectiveAtLessThanEqualOrderByEffectiveAtDesc(
            Long organisationId, LocalDateTime effectiveAt);

    List<OrganisationBillingConfiguration> findAllByOrderByOrganisationIdAscEffectiveAtDesc();
}
