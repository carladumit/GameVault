package com.carladumit.gamevault.catalogo;

import com.carladumit.gamevault.catalogo.dto.EstudioCreateDTO;
import com.carladumit.gamevault.catalogo.dto.EstudioResponseDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class EstudioService {
    private final EstudioRepository estudioRepository;

    @Transactional(readOnly = true)
    public EstudioResponseDTO findById(Long id) {
        return estudioRepository.findById(id)
                .map(this::mapToDTO)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Estudio no encontrado"));
    }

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
}

