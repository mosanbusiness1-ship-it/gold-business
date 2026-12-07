package com.mo.core.dtos.organisationsDtos;

import com.mo.core.enums.OrganisationAudience;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record OrganisationBenefitRequest(
        @NotBlank String name,
        String description,
        @NotNull OrganisationAudience audience,
        Boolean enabled
) {}
