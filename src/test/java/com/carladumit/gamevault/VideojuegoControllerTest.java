package com.carladumit.gamevault;

import com.carladumit.gamevault.catalogo.VideojuegoController;
import com.carladumit.gamevault.catalogo.VideojuegoService;
import com.carladumit.gamevault.catalogo.dto.VideojuegoCreateDTO;
import com.carladumit.gamevault.catalogo.dto.VideojuegoResponseDTO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(VideojuegoController.class)
@AutoConfigureMockMvc(addFilters = false)
class VideojuegoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private VideojuegoService videojuegoService;

    @Test
    void getAll_DebeDevolverVideojuegosPaginados() throws Exception {
        var dto = new VideojuegoResponseDTO(1L, "Hades", new BigDecimal("24.99"), LocalDate.of(2020, 9, 17), "Supergiant Games", Map.of());
        Page<VideojuegoResponseDTO> pagina = new PageImpl<>(List.of(dto));

        when(videojuegoService.findAllPaginated(any(), any())).thenReturn(pagina);

        mockMvc.perform(get("/api/v1/videojuegos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].titulo").value("Hades"));
    }

    @Test
    void getById_DebeDevolver404_CuandoNoExiste() throws Exception {
        when(videojuegoService.findById(999L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Videojuego no encontrado"));

        mockMvc.perform(get("/api/v1/videojuegos/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void create_DebeDevolver201_CuandoEsValido() throws Exception {
        var dto = new VideojuegoResponseDTO(1L, "Hades", new BigDecimal("24.99"), LocalDate.of(2020, 9, 17), "Supergiant Games", Map.of());

        when(videojuegoService.create(any(VideojuegoCreateDTO.class))).thenReturn(dto);

        String body = """
             {
               "titulo": "Hades",
               "precio": 24.99,
               "fechaLanzamiento": "2020-09-17",
               "estudioId": 1
             }
            """;

        mockMvc.perform(post("/api/v1/videojuegos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.titulo").value("Hades"))
                .andExpect(jsonPath("$.precio").value(24.99));
    }

    @Test
    void update_DebeDevolver200_CuandoEsValido() throws Exception {
        var dto = new VideojuegoResponseDTO(1L, "Hades", new BigDecimal("9.99"), LocalDate.of(2020, 9, 17), "Supergiant Games", Map.of());
        when(videojuegoService.update(eq(1L), any(VideojuegoCreateDTO.class))).thenReturn(dto);

        String body = """
            {
              "titulo": "Hades",
              "precio": 9.99,
              "fechaLanzamiento": "2020-09-17",
              "estudioId": 1
            }
            """;

        mockMvc.perform(put("/api/v1/videojuegos/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.precio").value(9.99));
    }

    @Test
    void delete_DebeDevolver204_CuandoEsValido() throws Exception {
        doNothing().when(videojuegoService).delete(1L);
        mockMvc.perform(delete("/api/v1/videojuegos/1"))
                .andExpect(status().isNoContent());
    }

}
