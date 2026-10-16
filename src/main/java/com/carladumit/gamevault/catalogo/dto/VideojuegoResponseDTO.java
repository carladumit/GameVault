package com.carladumit.gamevault.catalogo.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record VideojuegoResponseDTO(
        Long id,
        String nombre,
        BigDecimal precio,
        LocalDate fechaLanzamiento,
        String nombreEstudio
) { }

