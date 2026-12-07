package com.mo.core.services;

import com.mo.core.dtos.organisationsDtos.OrganisationLegalTermsStatus;
import com.mo.core.model.organisations.Organisation;
import com.mo.core.model.organisations.OrganisationLegalTerms;
import com.mo.core.model.organisations.OrganisationLegalTermsAcceptance;
import com.mo.core.repositories.jpa.OrganisationBenefitRepository;
import com.mo.core.repositories.jpa.OrganisationLegalTermsAcceptanceRepository;
import com.mo.core.repositories.jpa.OrganisationLegalTermsRepository;
import com.mo.core.repositories.jpa.OrganisationRepository;
import com.mo.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrganisationPolicyServiceTest {

    private OrganisationRepository organisationRepository;
    private OrganisationLegalTermsRepository termsRepository;
    private OrganisationLegalTermsAcceptanceRepository acceptanceRepository;
    private OrganisationBenefitRepository benefitRepository;
    private UserRepository userRepository;
    private OrganisationPolicyService service;

    @BeforeEach
    void setUp() {
        organisationRepository = mock(OrganisationRepository.class);
        termsRepository = mock(OrganisationLegalTermsRepository.class);
        acceptanceRepository = mock(OrganisationLegalTermsAcceptanceRepository.class);
        benefitRepository = mock(OrganisationBenefitRepository.class);
        userRepository = mock(UserRepository.class);
        service = new OrganisationPolicyService(
                organisationRepository,
                termsRepository,
                acceptanceRepository,
                benefitRepository,
                userRepository
        );
    }

    @Test
    void requiredTermsAreMissingUntilAcceptedForCurrentVersion() {
        Organisation organisation = Organisation.builder().id(1L).build();
        OrganisationLegalTerms terms = OrganisationLegalTerms.builder()
                .id(10L)
                .organisation(organisation)
                .title("Règles")
                .content("Conditions")
                .version(2)
                .required(true)
                .enabled(true)
                .build();

        when(organisationRepository.findById(1L)).thenReturn(Optional.of(organisation));
        when(termsRepository.findByOrganisationIdAndEnabledTrue(1L)).thenReturn(List.of(terms));
        when(acceptanceRepository.findByTermsIdAndUserIdAndAcceptedVersion(10L, 5L, 2))
                .thenReturn(Optional.empty());

        OrganisationLegalTermsStatus status = service.getTermsStatus(1L, 5L);

        assertFalse(status.compliant());
        assertEquals(1, status.missing_terms().size());
    }

    @Test
    void ensuresAcceptanceForUpdatedTermsVersion() {
        Organisation organisation = Organisation.builder().id(1L).build();
        OrganisationLegalTerms terms = OrganisationLegalTerms.builder()
                .id(10L)
                .organisation(organisation)
                .title("Règles")
                .content("Nouvelles conditions")
                .version(3)
                .required(true)
                .enabled(true)
                .build();

        when(organisationRepository.findById(1L)).thenReturn(Optional.of(organisation));
        when(termsRepository.findByOrganisationIdAndEnabledTrue(1L)).thenReturn(List.of(terms));
        when(acceptanceRepository.findByTermsIdAndUserIdAndAcceptedVersion(10L, 5L, 3))
                .thenReturn(Optional.of(mock(OrganisationLegalTermsAcceptance.class)));

        OrganisationLegalTermsStatus status = service.getTermsStatus(1L, 5L);

        assertTrue(status.compliant());
        assertTrue(status.missing_terms().isEmpty());
    }
}
