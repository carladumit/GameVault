package com.carladumit.gamevault.catalogo;

import com.carladumit.gamevault.catalogo.dto.EstudioCreateDTO;
import com.carladumit.gamevault.catalogo.dto.EstudioResponseDTO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/videojuegos")
@RequiredArgsConstructor
public class EstudioController {
    private final EstudioService estudioService;

    @GetMapping
    public ResponseEntity<List<EstudioResponseDTO>> getAll() {
        return ResponseEntity.ok(estudioService.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<EstudioResponseDTO> getById(@PathVariable Long id) {
        return ResponseEntity.ok(estudioService.findById(id));
    }

    @PostMapping
    public ResponseEntity<EstudioResponseDTO> create(@Valid @RequestBody EstudioCreateDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(estudioService.create(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<EstudioResponseDTO> update(@PathVariable Long id, @Valid @RequestBody EstudioCreateDTO dto) {
        return ResponseEntity.ok(estudioService.update(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        estudioService.delete(id);
        return ResponseEntity.noContent().build();
    }
}

