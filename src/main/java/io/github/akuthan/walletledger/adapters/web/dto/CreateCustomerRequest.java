package io.github.akuthan.walletledger.adapters.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCustomerRequest(
    @NotBlank @Size(max = 200) String fullName, @NotBlank @Email @Size(max = 320) String email) {}
