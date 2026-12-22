package com.mo.auth;


import lombok.Data;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Data
public class RegisterUserDto {
    private String fullName;
    private String email;
    private String password;

    @Size(max = 16)
    @Pattern(regexp = "[A-Za-z]{2,3}([_-][A-Za-z0-9]{2,8})*", message = "Language must be a valid language tag, e.g. fr or en-US")
    private String language;
}
