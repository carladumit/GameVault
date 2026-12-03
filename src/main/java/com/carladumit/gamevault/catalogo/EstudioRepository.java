package com.carladumit.gamevault.catalogo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface EstudioRepository extends JpaRepository<Estudio, Long> , JpaSpecificationExecutor<Estudio> {
    @Query("SELECT e FROM Estudio e JOIN e.videojuegos v GROUP BY e ORDER BY COUNT(v) DESC, e.nombre ASC")
    List<Estudio> rankingPorNumeroDeVideojuegos();

    @Query(value = """
             SELECT e.nombre AS nombre, COUNT(v.id) AS total, ROW_NUMBER() OVER (ORDER BY COUNT(v.id) DESC, e.nombre ASC) AS posicion
             FROM estudio e JOIN videojuego v ON v.estudio_id = e.id
             GROUP BY e.id, e.nombre
             ORDER BY posicion
             """, nativeQuery = true)
    List<Object[]> rankingConPosicion();
}
