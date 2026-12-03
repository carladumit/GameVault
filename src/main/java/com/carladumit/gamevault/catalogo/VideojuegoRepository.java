package com.carladumit.gamevault.catalogo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

public interface VideojuegoRepository extends JpaRepository<Videojuego, Long>, JpaSpecificationExecutor<Videojuego> {
    List<Videojuego> findTop5ByOrderByFechaLanzamientoDesc();

    List<Videojuego> findByEstudioIdAndPrecioLessThanOrderByPrecioAsc(Long id, BigDecimal precioMax);

    @Query("SELECT v FROM Videojuego v WHERE v.estudio.nombre = :nombreEstudio")
    List<Videojuego> buscarPorNombreDeEstudio(@Param("nombreEstudio") String nombreEstudio);

    @Modifying
    @Transactional
    @Query("UPDATE Videojuego v SET v.precio = v.precio * 0.9 WHERE v.estudio.id = :estudioId")
    int aplicarDescuento(@Param("estudioId") Long estudioId);

    @Query(value = """
            SELECT * FROM videojuego
            WHERE jsonb_exists(detalles_plataforma, :plataforma)
            """, nativeQuery = true)
    List<Videojuego> buscarPorPlataformaNativo(@Param("plataforma") String plataforma);

    @Query(value = """
            SELECT * FROM videojuego
            WHERE detalles_plataforma -> 'switch' ->> 'idApp' = :idApp
""", nativeQuery = true)
    List<Videojuego> buscarPorIdAppSwitchNativo(@Param("idApp") String idApp);

}