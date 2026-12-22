package com.mo.core.dtos.organisationsDtos;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.mo.core.enums.OrganisationType;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record OrganisationCertifierDTO(
        Long id,
        String name,
        String logoUrl,
        OrganisationType type) {
}