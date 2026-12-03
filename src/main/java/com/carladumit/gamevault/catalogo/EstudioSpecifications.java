package com.carladumit.gamevault.catalogo;

import org.springframework.data.jpa.domain.Specification;

public final class EstudioSpecifications {

    private EstudioSpecifications() {}

    public static Specification<Estudio> nombreContiene(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            return Specification.unrestricted();
        }

        return (root, query, criteriaBuilder) ->
                criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("nombre")),
                        "%" + nombre.toLowerCase() + "%"
                );
    }

    public static Specification<Estudio> paisContiene(String pais) {
        if (pais == null || pais.isBlank()) {
            return Specification.unrestricted();
        }

        return (root, query, criteriaBuilder) ->
                criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("pais")),
                        "%" + pais.toLowerCase() + "%"
                );
    }
}
