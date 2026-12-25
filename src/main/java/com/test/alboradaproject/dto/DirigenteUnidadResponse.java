package com.test.alboradaproject.dto;

import java.util.List;

public record DirigenteUnidadResponse(String nombre, List<String> roles, boolean tesorero) {
}
