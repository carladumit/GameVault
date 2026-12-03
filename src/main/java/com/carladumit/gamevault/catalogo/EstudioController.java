package com.carladumit.gamevault.catalogo;

import com.carladumit.gamevault.catalogo.dto.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/estudios")
@RequiredArgsConstructor
public class EstudioController {
    private final EstudioService estudioService;

    @Operation(summary = "Listar todos los estudios")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de estudios (puede estar vacía)")
    })
    @GetMapping
    public ResponseEntity<List<EstudioResponseDTO>> getAll() {
        return ResponseEntity.ok(estudioService.findAll());
    }

    @Operation(summary = "Obtener un estudio por su id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Estudio encontrado"),
            @ApiResponse(responseCode = "404", description = "No existe ningún estudio con ese id")
    })
    @GetMapping("/{id}")
    public ResponseEntity<EstudioResponseDTO> getById(@PathVariable Long id) {
        return ResponseEntity.ok(estudioService.findById(id));
    }

    @Operation(summary = "Crear un estudio nuevo")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Estudio creado correctamente"),
            @ApiResponse(responseCode = "400", description = "El cuerpo de la petición no supera las validaciones"),
    })
    @PostMapping
    public ResponseEntity<EstudioResponseDTO> create(@Valid @RequestBody EstudioCreateDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(estudioService.create(dto));
    }

    @Operation(summary = "Actualizar un estudio existente")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Estudio actualizado correctamente"),
            @ApiResponse(responseCode = "400", description = "El cuerpo de la petición no supera las validaciones"),
            @ApiResponse(responseCode = "404", description = "No existe ningún estudio con ese id")
    })
    @PutMapping("/{id}")
    public ResponseEntity<EstudioResponseDTO> update(@PathVariable Long id, @Valid @RequestBody EstudioCreateDTO dto) {
        return ResponseEntity.ok(estudioService.update(id, dto));
    }

    @Operation(summary = "Borrar un estudio")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Estudio borrado correctamente"),
            @ApiResponse(responseCode = "404", description = "No existe ningún estudio con ese id")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        estudioService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Ranking de estudios por número de videojuegos publicados")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Ranking completo, ordenado de más a menos videojuegos")
    })
    @GetMapping("/ranking")
    public ResponseEntity<List<EstudioRankingDTO>> getRanking() {
        return ResponseEntity.ok(estudioService.obtenerRanking());
    }

    @Operation(summary = "Ranking de estudios con su posición numérica")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Ranking completo, con la posición de cada estudio ya calculada")
    })
    @GetMapping("/ranking-con-posicion")
    public ResponseEntity<List<EstudioRankingConPosicionDTO>> getRankingConPosicion() {
        return ResponseEntity.ok(estudioService.obtenerRankingConPosicion());
    }

    @Operation(summary = "Buscar estudios con filtros opcionales")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Estudios que cumplen los filtros indicados (puede estar vacía)")
    })
    @GetMapping("/buscar")
    public ResponseEntity<List<EstudioResponseDTO>> getAll(@ParameterObject @ModelAttribute EstudioFiltroDTO filtro){
        return ResponseEntity.ok(estudioService.findByFiltro(filtro));
    }
}

