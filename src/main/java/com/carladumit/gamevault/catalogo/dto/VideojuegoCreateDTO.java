package com.carladumit.gamevault.catalogo.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

public record VideojuegoCreateDTO(
        @NotBlank (message = "El título no puede estar vacío")
        @Size (max = 150, message = "El título no puede superar los 150 caracteres")
        String titulo,

        @NotNull (message = "El precio es obligatorio")
        @PositiveOrZero (message = "El precio no puede ser negativo")
        BigDecimal precio,

        @NotNull (message = "La fecha de lanzamiento es obligatoria")
        @PastOrPresent (message = "La fecha de lanzamiento no puede ser futura")
        LocalDate fechaLanzamiento,

        @NotNull (message = "El id de estudio es obligatorio")
        @Positive (message = "El id de estudi0 debe ser positivo")
        Long estudioId,

        Map<String, Object>detallesPlataforma
) { }
