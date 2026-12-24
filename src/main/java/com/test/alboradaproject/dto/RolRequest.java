package com.test.alboradaproject.dto;

import jakarta.validation.constraints.NotBlank;

public record RolRequest(@NotBlank String rol) {
}
