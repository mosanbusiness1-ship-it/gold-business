package com.mo.core.dtos.organisationsDtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record OrganisationLegalTermsRequest(
        @NotBlank String title,
        @NotBlank String content,
        @Positive Integer version,
        Boolean required,
        Boolean enabled
) {}
