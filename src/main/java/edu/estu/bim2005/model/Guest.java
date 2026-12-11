package edu.estu.bim2005.model;

import edu.estu.bim2005.annotation.NotBlank;

public record Guest(
    int id,
    @NotBlank String fullName,
    @NotBlank String email,
    @NotBlank String phone,
    @NotBlank String city
) {}