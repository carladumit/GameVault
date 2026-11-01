package com.carladumit.gamevault.catalogo.dto;

import jakarta.validation.constraints.NotBlank;

public record EstudioCreateDTO(
        @NotBlank(message = "El nombre no puede estar vacío") String nombre,
        @NotBlank(message = "El país no puede estar vacío") String pais
) { }
