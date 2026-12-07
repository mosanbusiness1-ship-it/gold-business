package com.mo.core.dtos.organisationsDtos;

import com.mo.core.model.organisations.OrganisationLegalTerms;

import java.util.List;

public record OrganisationLegalTermsStatus(
        boolean compliant,
        List<OrganisationLegalTerms> required_terms,
        List<OrganisationLegalTerms> missing_terms
) {}
