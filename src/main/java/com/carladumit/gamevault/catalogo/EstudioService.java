package com.carladumit.gamevault.catalogo;

import com.carladumit.gamevault.catalogo.dto.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class EstudioService {
    private final EstudioRepository estudioRepository;

    private EstudioResponseDTO mapToDTO(Estudio e) {
        return new EstudioResponseDTO(
                e.getId(), e.getNombre(), e.getPais()
        );
    }

    @Transactional(readOnly = true)
    public List<EstudioResponseDTO> findAll() {
        return estudioRepository.findAll()
                .stream()
                .map(this::mapToDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public EstudioResponseDTO findById(Long id) {
        return estudioRepository.findById(id)
                .map(this::mapToDTO)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Estudio no encontrado"));
    }

    @Transactional
    public EstudioResponseDTO create(EstudioCreateDTO dto) {
        Estudio e = new Estudio();
        e.setNombre(dto.nombre());
        e.setPais(dto.pais());

        return mapToDTO(estudioRepository.save(e));
    }

    @Transactional
    public EstudioResponseDTO update(Long id, EstudioCreateDTO dto) {
        Estudio e = estudioRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Estudio no encontrado"));

        e.setNombre(dto.nombre());
        e.setPais(dto.pais());

        return mapToDTO(estudioRepository.save(e));
    }

    @Transactional
    public void delete(Long id) {
        if (!estudioRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Estudio no encontrado");
        }
        estudioRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public List<EstudioRankingDTO> obtenerRanking() {
        return estudioRepository.rankingPorNumeroDeVideojuegos()
                .stream()
                .map(e -> new EstudioRankingDTO(e.getNombre(), e.getVideojuegos().size()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EstudioRankingConPosicionDTO> obtenerRankingConPosicion() {
        return estudioRepository.rankingConPosicion()
                .stream()
                .map(fila -> new EstudioRankingConPosicionDTO(
                        (String) fila[0],
                        ((Number) fila[1]).intValue(),
                        ((Number) fila[2]).intValue()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EstudioResponseDTO> findByFiltro(EstudioFiltroDTO filtro) {
        Specification<Estudio> spec = Specification
                .where(EstudioSpecifications.nombreContiene(filtro.nombre()))
                .and(EstudioSpecifications.paisContiene(filtro.pais()));

        return estudioRepository.findAll(spec)
                .stream()
                .map(this::mapToDTO)
                .toList();
    }
}

