package com.carladumit.gamevault.catalogo.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

public record VideojuegoFiltroDTO(
        String titulo,
        BigDecimal precioMin,
        BigDecimal precioMax,
        Long estudioId,
        String plataforma,
        String idAppSwitch,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde
) {}