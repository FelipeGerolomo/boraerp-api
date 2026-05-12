package com.boraerp.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
	@NotBlank @Size(max = 120) String firstName,
	@NotBlank @Size(max = 120) String lastName,
	@Size(max = 30) String phone,
	@NotBlank @Size(max = 180) String companyName,
	@NotBlank @Size(min = 14, max = 14) String cnpj,
	@NotBlank @Email @Size(max = 255) String email,
	@NotBlank @Size(min = 8, max = 255) String password
) {
}
