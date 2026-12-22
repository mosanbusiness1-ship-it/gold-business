package com.mo.core.dtos.usersDtos;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateLanguageRequest {

    @NotBlank
    @Size(max = 16)
    @Pattern(regexp = "[A-Za-z]{2,3}([_-][A-Za-z0-9]{2,8})*", message = "Language must be a valid language tag, e.g. fr or en-US")
    private String language;
}