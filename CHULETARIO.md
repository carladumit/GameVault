# Chuleta Spring Boot REST

## 0. Preparación: variables, login y token

```bash
BASE=http://localhost:8080
```

### Obtener un token JWT

```bash
curl -s -X POST "$BASE/api/v1/auth/login" \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"TU_PASSWORD_ADMIN"}'

TOKEN="pega-aqui-el-token-de-admin"
```

### Usuario USER


```bash
curl -i -X POST "$BASE/api/v1/auth/register" \
  -H "Content-Type: application/json" \
  -d '{"username":"user","password":"user12345"}'        

curl -s -X POST "$BASE/api/v1/auth/login" \
  -H "Content-Type: application/json" \
  -d '{"username":"user","password":"user12345"}' 
```

### Usar el token en las peticiones protegidas

```bash
curl -i "$BASE/api/v1/auth/me" -H "Authorization: Bearer $TOKEN"

// POST protegido, con el token de admin
curl -i -X POST http://localhost:8080/api/v1/videojuegos \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"titulo":"Celeste","precio":19.99,"fechaLanzamiento":"2018-01-25","estudioId":1}'

```

### Códigos de estado
| Código HTTP | HttpStatus | Uso |
|---|---|---|
| 200 OK | `HttpStatus.OK` | Petición realizada correctamente. |
| 201 Created | `HttpStatus.CREATED` | Se ha creado un recurso (POST). |
| 204 No Content | `HttpStatus.NO_CONTENT` | Operación correcta, pero sin devolver datos (DELETE). |
| 400 Bad Request | `HttpStatus.BAD_REQUEST` | Datos enviados incorrectos o inválidos. |
| 401 Unauthorized | `HttpStatus.UNAUTHORIZED` | El usuario no está autenticado. |
| 403 Forbidden | `HttpStatus.FORBIDDEN` | El usuario está autenticado, pero no tiene permisos. |
| 404 Not Found | `HttpStatus.NOT_FOUND` | El recurso solicitado no existe. |
| 405 Method Not Allowed | `HttpStatus.METHOD_NOT_ALLOWED` | Se utiliza un método HTTP no permitido para esa ruta. |
| 409 Conflict | `HttpStatus.CONFLICT` | Conflicto con el estado actual del recurso (duplicados, por ejemplo). |
| 500 Internal Server Error | `HttpStatus.INTERNAL_SERVER_ERROR` | Error inesperado en el servidor. |
| 503 Service Unavailable | `HttpStatus.SERVICE_UNAVAILABLE` | El servidor no puede atender la petición temporalmente. |

### Resumen curl

-i	Muestra cabeceras de respuesta HTTP (código 200, 400, Content-Type, etc.) junto con el cuerpo.
-X	Especifica el método HTTP (GET, POST, PUT, PATCH, DELETE).
-H	Añade una cabecera (Content-Type: application/json o Authorization: Bearer ...).
-d	Envía datos en el cuerpo (o @datos.json para leer desde fichero).
-u	Envía credenciales para autenticación HTTP Basic ( -u usuario:clave).
-s	Modo silencioso
-v	Modo verbose (muestra petición enviada, cabeceras y detalles de conexión).

## 1. Mapa del proyecto y orden de trabajo


### Funcionalidad nueva

1. **Entidad** (el modelo) → 2. **Repository** (la consulta) → 3. **DTOs** (entrada con validación / salida) →
4. **Service** (lógica, `@Transactional`, mapeo a DTO) → 5. **Controller** (ruta, verbo, `@Valid`, `ResponseEntity`, `@Operation`) →
6. **SecurityConfig** (¿quién puede llamarlo?) → 7. **Handler de errores** (si hay un caso nuevo) → 8. **Test** → 9. `curl`/Swagger (http://localhost:8080/swagger-ui/index.html).



## 2. Consultas y endpoints de lectura

### Cuál elegir

| Necesito... | Usa |
|---|---|
| Buscar por 1-3 campos, consulta **fija y simple** | Método derivado (2.1) |
| Filtros **opcionales y combinables** que cambian en cada petición | Specification (2.2 / 2.3) |
| Consulta **fija pero compleja** (joins, agregaciones `COUNT/AVG`, `GROUP BY`) | `@Query` JPQL (2.4) |
| Algo que JPQL no puede (funciones de ventana, operadores JSONB, SQL específico de PostgreSQL) | `@Query(nativeQuery = true)` (2.5) |
| Modificar muchas filas de golpe | `@Modifying @Query` (2.6) |

---

### 2.1 Endpoint con métodos derivados (`findBy...And...`)

**Objetivo:** `GET /api/v1/videojuegos/mas-baratos?estudioId=1&precioMax=20` → videojuegos del estudio con precio **menor** que `precioMax`, ordenados por precio ascendente.

**Paso 1: Repository.**

```java
public interface VideojuegoRepository extends JpaRepository<Videojuego, Long>, JpaSpecificationExecutor<Videojuego> {

    List<Videojuego> findByEstudioIdAndPrecioLessThanOrderByPrecioAsc(Long estudioId, BigDecimal precio);
}

```

**Paso 2: Service.**

```java
@Transactional(readOnly = true)
public List<VideojuegoResponseDTO> buscarMasBaratos(Long estudioId, BigDecimal precioMax) {
    return videojuegoRepository
            .findByEstudioIdAndPrecioLessThanOrderByPrecioAsc(estudioId, precioMax)
            .stream()
            .map(this::mapToDTO)
            .toList();
}
```

**Paso 3: Controller.**

```java
@Operation(summary = "Videojuegos de un estudio más baratos que un precio, de menor a mayor precio")
@ApiResponses({
        @ApiResponse(responseCode = "200", description = "Listado (puede estar vacío)"),
        @ApiResponse(responseCode = "400", description = "Falta un parámetro o tiene un tipo inválido")
})
@GetMapping("/mas-baratos")
public ResponseEntity<List<VideojuegoResponseDTO>> getMasBaratos(
        @RequestParam Long estudioId,
        @RequestParam BigDecimal precioMax) {
    return ResponseEntity.ok(videojuegoService.buscarMasBaratos(estudioId, precioMax));
}
```

**curl** 

```bash
curl -s "$BASE/api/v1/videojuegos/mas-baratos?estudioId=1&precioMax=20"
```
---

### 2.2 Endpoint con Specification

**Objetivo:** `GET /api/v1/videojuegos/buscar?pais=Francia&precioMax=30` → filtros opcionales sobre un campo de **otra entidad** (join con `Estudio`).

**Paso 1: Specification**

```java
import jakarta.persistence.criteria.Join;

public static Specification<Videojuego> deEstudioDelPais(String pais) {
    if (pais == null || pais.isBlank()) {
        return Specification.unrestricted();
    }
    return (root, query, criteriaBuilder) -> {
        Join<Videojuego, Estudio> estudio = root.join("estudio");   // JOIN por el nombre del campo Java
        return criteriaBuilder.equal(
                criteriaBuilder.lower(estudio.get("pais")),
                pais.toLowerCase());
    };
}
```

Plantillas de las piezas más comunes:

```java
// Igualdad
return (root, query, cb) -> cb.equal(root.get("campo"), valor);
// Texto que contiene (sin distinguir mayúsculas)
return (root, query, cb) -> cb.like(cb.lower(root.get("titulo")), "%" + texto.toLowerCase() + "%");
// Rango
return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("precio"), min);
return (root, query, cb) -> cb.lessThanOrEqualTo(root.get("precio"), max);
// Filtrar por el id de la relación (sin join)
return (root, query, cb) -> cb.equal(root.get("estudio").get("id"), estudioId);
```

**Paso 2: Service.**

```java
@Transactional(readOnly = true)
public List<VideojuegoResponseDTO> buscarPorPais(String pais, BigDecimal precioMax) {
    Specification<Videojuego> spec = Specification
            .where(VideojuegoSpecifications.deEstudioDelPais(pais))
            .and(VideojuegoSpecifications.precioMenorOIgualA(precioMax));

    return videojuegoRepository.findAll(spec)
            .stream()
            .map(this::mapToDTO)
            .toList();
}
```

**Paso 3: Controller**:

```java
@Operation(summary = "Buscar videojuegos por país del estudio y precio máximo (ambos opcionales)")
@ApiResponses({ @ApiResponse(responseCode = "200", description = "Listado (puede estar vacío)") })
@GetMapping("/buscar")
public ResponseEntity<List<VideojuegoResponseDTO>> buscar(
        @RequestParam(required = false) String pais,
        @RequestParam(required = false) BigDecimal precioMax) {
    return ResponseEntity.ok(videojuegoService.buscarPorPais(pais, precioMax));
}
```

**curl:**

```bash
curl -s "$BASE/api/v1/videojuegos/buscar?pais=Francia"
curl -s "$BASE/api/v1/videojuegos/buscar?pais=estados%20unidos&precioMax=15"
curl -s "$BASE/api/v1/videojuegos/buscar"           
```

**Cuidado:** `root.get("precio")` usa el **nombre del campo Java**. Si te equivocas, **no falla al arrancar: falla al ejecutar la búsqueda** (a diferencia de `@Query`, que se valida al arrancar).

---

### 2.3 Añadir un filtro nuevo a `findAllPaginated`

**Objetivo:** que `GET /api/v1/videojuegos` acepte `fechaDesde` (videojuegos lanzados a partir de esa fecha)

**Paso 1: Specification.**

```java
public static Specification<Videojuego> lanzadoDesde(LocalDate fechaDesde) {
    if (fechaDesde == null) {
        return Specification.unrestricted();
    }
    return (root, query, criteriaBuilder) ->
            criteriaBuilder.greaterThanOrEqualTo(root.get("fechaLanzamiento"), fechaDesde);
}
```

**Paso 2: añadir el campo al record de filtros** (si es una fecha, indica el formato ISO:

```java
public record VideojuegoFiltroDTO(
        String titulo,
        BigDecimal precioMin,
        BigDecimal precioMax,
        Long estudioId,
        String plataforma,
        String idAppSwitch,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde
) {}
```

**Paso 3: encadenarlo en el service:**

```java
Specification<Videojuego> spec = Specification
        .where(VideojuegoSpecifications.tituloContiene(filtro.titulo()))
        //[...]
        .and(VideojuegoSpecifications.lanzadoDesde(filtro.fechaDesde()));         
```

**curl** 

```bash
curl -s "$BASE/api/v1/videojuegos?fechaDesde=2020-01-01"
```
---

### 2.4 Endpoint con `@Query` JPQL

**JPQL trabaja con entidades y propiedades Java**, no con tablas y columnas: `FROM Videojuego v WHERE v.estudio.pais = ...`.

#### a) Consulta fija con parámetros

**Objetivo:** `GET /api/v1/videojuegos/por-pais?pais=Francia&precioMin=10`


```java
// VideojuegoRepository
@Query("""
        SELECT v FROM Videojuego v
        WHERE v.estudio.pais = :pais AND v.precio >= :precioMin
        ORDER BY v.precio DESC
        """)
List<Videojuego> buscarPorPaisYPrecioMinimo(@Param("pais") String pais, @Param("precioMin") BigDecimal precioMin);
```

- **`@Param("x")` debe coincidir exactamente con `:x`** de la consulta (si no, error al arrancar).
- `LIKE` sin distinguir mayúsculas: `WHERE LOWER(v.titulo) LIKE LOWER(CONCAT('%', :texto, '%'))`.

```java
// VideojuegoService
@Transactional(readOnly = true)
public List<VideojuegoResponseDTO> buscarPorPaisYPrecioMinimo(String pais, BigDecimal precioMin) {
    return videojuegoRepository.buscarPorPaisYPrecioMinimo(pais, precioMin)
    .stream().map(this::mapToDTO).toList();
}

// VideojuegoController
@GetMapping("/por-pais")
public ResponseEntity<List<VideojuegoResponseDTO>> getPorPais(@RequestParam String pais,
                                                              @RequestParam BigDecimal precioMin) {
    return ResponseEntity.ok(videojuegoService.buscarPorPaisYPrecioMinimo(pais, precioMin));
}
```

```bash
curl -s "$BASE/api/v1/videojuegos/por-pais?pais=Estados%20Unidos&precioMin=15"
```

#### b) Agregación (`COUNT`, `AVG`, `SUM`... con `GROUP BY`) que devuelve un DTO

**Objetivo:** `GET /api/v1/estudios/precio-medio` → nombre del estudio y precio medio de sus videojuegos.

```java
// dto/EstudioPrecioMedioDTO.java
public record EstudioPrecioMedioDTO(String nombreEstudio, Double precioMedio) { }

// EstudioRepository  (constructor expression: SELECT new <nombre completo de la clase>(...))
@Query("""
        SELECT new com.carladumit.gamevault.catalogo.dto.EstudioPrecioMedioDTO(e.nombre, AVG(v.precio))
        FROM Estudio e JOIN e.videojuegos v
        GROUP BY e.id, e.nombre
        ORDER BY AVG(v.precio) DESC
        """)
List<EstudioPrecioMedioDTO> precioMedioPorEstudio();

// EstudioService  (ya viene como DTO: no hace falta mapear)
@Transactional(readOnly = true)
public List<EstudioPrecioMedioDTO> obtenerPrecioMedio() {
    return estudioRepository.precioMedioPorEstudio();
}

// EstudioController
@GetMapping("/precio-medio")
public ResponseEntity<List<EstudioPrecioMedioDTO>> getPrecioMedio() {
    return ResponseEntity.ok(estudioService.obtenerPrecioMedio());
}
```

```bash
curl -s "$BASE/api/v1/estudios/precio-medio"
```

> `JOIN` (interno) **excluye los estudios sin videojuegos**. Si los quieres con cero, usa `LEFT JOIN`.

---

### 2.5 Endpoint con `@Query` nativa (SQL)

Úsala cuando JPQL no llegue (funciones de ventana, operadores JSONB...). **A cambio:** pierdes independencia del motor y usas **nombres de tabla y columna** (`fecha_lanzamiento`, `estudio_id`), no de entidad.

#### a) Devuelve entidades (`SELECT *`)

```java
// VideojuegoRepository
@Query(value = """
        SELECT * FROM videojuego
        WHERE precio BETWEEN :min AND :max
        ORDER BY precio
        """, nativeQuery = true)
List<Videojuego> buscarPorRangoPrecioNativo(@Param("min") BigDecimal min, @Param("max") BigDecimal max);
```

`SELECT *` solo puede mapearse a la entidad si devuelve **todas** sus columnas. Service y controller son idénticos a los de 2.4.a (`GET /por-rango-precio?min=10&max=20`).

#### b) Devuelve columnas sueltas (`Object[]` por fila)

**Objetivo:** `GET /api/v1/estudios/videojuegos-por-pais` → cuántos videojuegos hay por país.


```java
// dto/PaisTotalDTO.java
public record PaisTotalDTO(String pais, long total) { }

// EstudioRepository
@Query(value = """
        SELECT e.pais AS pais, COUNT(v.id) AS total
        FROM estudio e JOIN videojuego v ON v.estudio_id = e.id
        GROUP BY e.pais
        ORDER BY total DESC
        """, nativeQuery = true)
List<Object[]> contarVideojuegosPorPais();

// EstudioService: hay que convertir cada fila a mano
@Transactional(readOnly = true)
public List<PaisTotalDTO> videojuegosPorPais() {
    return estudioRepository.contarVideojuegosPorPais().stream()
            .map(fila -> new PaisTotalDTO((String) fila[0], ((Number) fila[1]).longValue()))
            .toList();
}

// EstudioController
@GetMapping("/videojuegos-por-pais")
public ResponseEntity<List<PaisTotalDTO>> getVideojuegosPorPais() {
    return ResponseEntity.ok(estudioService.videojuegosPorPais());
}
```

> Los `COUNT`/`ROW_NUMBER` de PostgreSQL llegan como `Number` (`Long`/`BigInteger`): usa `((Number) fila[i]).longValue()` en vez de castear a `Long`.

```bash
curl -s "$BASE/api/v1/estudios/videojuegos-por-pais"
```

---

### 2.6 Actualización masiva con `@Modifying`

**Objetivo:** `POST /api/v1/videojuegos/recargo/{estudioId}?porcentaje=10` (solo ADMIN) → sube un % el precio de todos los videojuegos de un estudio. Devuelve cuántos se modificaron.

**Paso 1: Repository.**

```java
@Modifying(clearAutomatically = true)     // limpia la caché de Hibernate: sin esto muestra precios antiguos
@Transactional                            
@Query("UPDATE Videojuego v SET v.precio = v.precio * :factor WHERE v.estudio.id = :estudioId")
int aplicarRecargo(@Param("estudioId") Long estudioId, @Param("factor") BigDecimal factor);

// Service

@Transactional
public int aplicarRecargo(Long estudioId, BigDecimal porcentaje) {
    if (!estudioRepository.existsById(estudioId)) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Estudio no encontrado");
    }
    if (porcentaje.compareTo(BigDecimal.ONE) < 0 || porcentaje.compareTo(new BigDecimal("100")) > 0) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El porcentaje debe estar entre 1 y 100");
    }
    BigDecimal factor = BigDecimal.ONE.add(porcentaje.divide(new BigDecimal("100")));
    return videojuegoRepository.aplicarRecargo(estudioId, factor);
}


// Controller

@PostMapping("/recargo/{estudioId}")
public ResponseEntity<Map<String, Integer>> aplicarRecargo(@PathVariable Long estudioId,@RequestParam BigDecimal porcentaje) {
    int actualizados = videojuegoService.aplicarRecargo(estudioId, porcentaje);
    return ResponseEntity.ok(Map.of("videojuegosActualizados", actualizados));
}


// SecurityConfig

.requestMatchers(HttpMethod.POST, "/api/v1/videojuegos/recargo/*").hasRole("ADMIN")
```

**curl**

```bash
curl -s -X POST "$BASE/api/v1/videojuegos/recargo/1?porcentaje=10" \
  -H "Authorization: Bearer $TOKEN"
# {"videojuegosActualizados":5}

curl -i -X POST "$BASE/api/v1/videojuegos/recargo/1?porcentaje=10"                              # 401 sin token
curl -i -X POST "$BASE/api/v1/videojuegos/recargo/1?porcentaje=10" -H "Authorization: Bearer $TOKEN_USER"   # 403 rol USER
curl -i -X POST "$BASE/api/v1/videojuegos/recargo/999?porcentaje=10" -H "Authorization: Bearer $TOKEN"      # 404
curl -i -X POST "$BASE/api/v1/videojuegos/recargo/1?porcentaje=500" -H "Authorization: Bearer $TOKEN"      # 400
```

## 3. Entidades y JSONB

### 3.1 Atributo nuevo de tipo normal

**Objetivo:** añadir `genero` (texto, opcional) a `Videojuego`.

**Clases afectadas**

| # | Clase | Qué cambia |
|---|---|---|
| 1 | `Videojuego` (entidad) | Nuevo campo |
| 2 | `VideojuegoCreateDTO` | Nuevo componente con validación |
| 3 | `VideojuegoResponseDTO` | Nuevo componente |
| 4 | `VideojuegoService` | `mapToDTO`, `create` **y** `update` |
| 5 | `data.sql` | Nueva columna en los `INSERT` |
| 6 | Tests | Todas las llamadas `new VideojuegoResponseDTO(...)` / `new VideojuegoCreateDTO(...)` y los JSON de los cuerpos |
| 7 | *(opcional, si se filtra por él)* | `VideojuegoFiltroDTO` + `VideojuegoSpecifications` + `findAllPaginated` (receta 2.3) |

**Paso 1: Entidad.**

```java
// Column es opcional; se utiliza cuando quieres personalizar la columna (longitud, nombre, nullable, unique, etc.).
@Column(length = 50)
private String genero;
```

**Paso 2: DTO de entrada**

```java
public record VideojuegoCreateDTO(
    //[...]
        @Size(max = 50, message = "El género no puede superar los 50 caracteres")
        String genero                                  
) { }
```

**Paso 3: DTO de salida.**

```java
public record VideojuegoResponseDTO(
        Long id, String titulo, BigDecimal precio, LocalDate fechaLanzamiento,
        String nombreEstudio, Map<String, Object> detallesPlataforma,
        String genero                                   
) { }
```

**Paso 4: Service.** 

```java
private VideojuegoResponseDTO mapToDTO(Videojuego v) {
    return new VideojuegoResponseDTO(
            v.getId(), v.getTitulo(), v.getPrecio(), v.getFechaLanzamiento(),
            v.getEstudio().getNombre(), v.getDetallesPlataforma(),
            v.getGenero());                              
}

// en create(...) Y en update(...):
v.setGenero(dto.genero());
```


### 3.2 Atributo nuevo de tipo JSONB


#### Caso A: una clave nueva dentro del JSONB que ya existe (p. ej. `ps5` en `detallesPlataforma`)

**No hay que cambiar código ni base de datos.** basta con enviar la clave nueva.

```bash
curl -s -X PUT "$BASE/api/v1/videojuegos/1" \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{
        "titulo": "Hades", "precio": 24.99, "fechaLanzamiento": "2020-09-17", "estudioId": 1,
        "detallesPlataforma": {"steam": {"idApp": 1145360}, "ps5": {"idApp": "PSN-77"}}
      }'
```

#### Caso B: una columna JSONB nueva (p. ej. `requisitos`)

**Clases afectadas:** entidad, `CreateDTO`, `ResponseDTO`, `mapToDTO`, `create`/`update`, `data.sql`, tests.

**Paso 1: Entidad.**

```java
@JdbcTypeCode(SqlTypes.JSON)
@Column(columnDefinition = "jsonb")
private Map<String, Object> requisitos;
```


**Paso 2: DTOs.** Mismo tipo `Map<String, Object>` en `VideojuegoCreateDTO` y `VideojuegoResponseDTO`.

**Paso 3: Service.** `v.setRequisitos(dto.requisitos());` en `create` y `update`, y `v.getRequisitos()` en `mapToDTO`.


```sql
INSERT INTO videojuego (titulo, precio, fecha_lanzamiento, estudio_id, detalles_plataforma, requisitos) VALUES
('Hades', 24.99, '2020-09-17', 1, '{"steam": {"idApp": 1145360}}'::jsonb,
 '{"minimos": {"ramGb": 4, "so": "Windows 7"}, "recomendados": {"ramGb": 8}}'::jsonb);
```

**curl:**

```bash
curl -s -X POST "$BASE/api/v1/videojuegos" \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{
        "titulo": "Celeste", "precio": 19.99, "fechaLanzamiento": "2018-01-25", "estudioId": 1,
        "requisitos": {"minimos": {"ramGb": 2}, "recomendados": {"ramGb": 4}}
      }'
```

### 3.3 Filtrar por JSONB

Datos de ejemplo de `detalles_plataforma`: `{"steam": {"idApp": 1145360}, "switch": {"idApp": "HDS01"}}`


#### a) Por existencia de una clave 

**Specification**

```java
public static Specification<Videojuego> disponibleEnPlataforma(String plataforma) {
    if (plataforma == null || plataforma.isBlank()) return Specification.unrestricted();
    return (root, query, cb) -> cb.isTrue(
            cb.function("jsonb_exists", Boolean.class,
                    root.get("detallesPlataforma"),
                    cb.literal(plataforma.toLowerCase())));
}
```

**Endpoint nativo propio**

```java
// Repository
@Query(value = "SELECT * FROM videojuego WHERE jsonb_exists(detalles_plataforma, :plataforma)", nativeQuery = true)
List<Videojuego> buscarPorPlataformaNativo(@Param("plataforma") String plataforma);

// Service
@Transactional(readOnly = true)
public List<VideojuegoResponseDTO> buscarPorPlataformaNativo(String plataforma) {
    return videojuegoRepository.buscarPorPlataformaNativo(plataforma).stream().map(this::mapToDTO).toList();
}

// Controller
@GetMapping("/por-plataforma-nativa")
public ResponseEntity<List<VideojuegoResponseDTO>> getPorPlataformaNativa(@RequestParam String plataforma) {
    return ResponseEntity.ok(videojuegoService.buscarPorPlataformaNativo(plataforma));
}
```

```bash
curl -s "$BASE/api/v1/videojuegos/por-plataforma-nativa?plataforma=switch"
curl -s "$BASE/api/v1/videojuegos?plataforma=switch&size=5"
```

#### b) Por valor anidado (steam.idApp = 1145360)

**Opción 1: Specification** (se integra en el listado paginado y se combina con otros filtros).

```java
// VideojuegoSpecifications
public static Specification<Videojuego> conIdAppSteam(String idApp) {
    if (idApp == null || idApp.isBlank()) return Specification.unrestricted();
    return (root, query, cb) -> cb.equal(
            cb.function("jsonb_extract_path_text", String.class,
                    root.get("detallesPlataforma"),   // columna JSONB
                    cb.literal("steam"),              // 1.ª clave
                    cb.literal("idApp")),             // 2.ª clave
            idApp);
}
```

Igual que en la **receta 2.3** (campo `idAppSteam` en `VideojuegoFiltroDTO` + `.and(VideojuegoSpecifications.conIdAppSteam(filtro.idAppSteam()))` en `findAllPaginated`):

```bash
curl -s "$BASE/api/v1/videojuegos?idAppSteam=1145360"      # solo Hades
curl -s "$BASE/api/v1/videojuegos?idAppSteam=1145360&precioMax=30&page=0&size=5"
```

**Opción 2: endpoint nativo.**

```java
// Repository
@Query(value = """
        SELECT * FROM videojuego
        WHERE detalles_plataforma -> 'steam' ->> 'idApp' = :idApp
        """, nativeQuery = true)
List<Videojuego> buscarPorIdAppSteamNativo(@Param("idApp") String idApp);

// Service: igual que el de plataforma, llamando a buscarPorIdAppSteamNativo
// Controller
@GetMapping("/por-idapp-steam-nativo")
public ResponseEntity<List<VideojuegoResponseDTO>> getPorIdAppSteamNativo(@RequestParam String idApp) {
    return ResponseEntity.ok(videojuegoService.buscarPorIdAppSteamNativo(idApp));
}
```

```bash
curl -s "$BASE/api/v1/videojuegos/por-idapp-steam-nativo?idApp=1145360"
# Ya existe en el proyecto el equivalente para Switch:
curl -s "$BASE/api/v1/videojuegos/por-idapp-switch-nativo?idApp=HDS01"
```

### 3.4 Entidad nueva con CRUD completo

**Objetivo:** gestionar `Genero` (`id`, `nombre` único) en `/api/v1/generos`: lectura pública, escritura solo ADMIN.

**Ficheros nuevos/afectados:** `Genero` · `GeneroRepository` · `GeneroCreateDTO` · `GeneroResponseDTO` · `GeneroService` · `GeneroController` · `SecurityConfig` · `data.sql`/tests.

```java
// Genero.java
public enum TipoGenero { INDIE, RPG, SIMULATION }
@Entity
@Table(name = "genero")
@Getter @Setter
public class Genero {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String nombre;

    @Enumerated(EnumType.STRING)         
    @Column(nullable = false)
    private TipoGenero tipo;

    @Column(nullable = false)  // nunca null          
    private boolean disponible = true;
}

// GeneroRepository.java
public interface GeneroRepository extends JpaRepository<Genero, Long> { }

// dto/GeneroCreateDTO.java
public record GeneroCreateDTO(@NotBlank(message = "El nombre no puede estar vacío") String nombre) { }

// dto/GeneroResponseDTO.java
public record GeneroResponseDTO(Long id, String nombre) { }
```

```java
// GeneroService.java
@Service
@RequiredArgsConstructor
public class GeneroService {
    private final GeneroRepository generoRepository;

    private GeneroResponseDTO mapToDTO(Genero g) { return new GeneroResponseDTO(g.getId(), g.getNombre()); }

    @Transactional(readOnly = true)
    public List<GeneroResponseDTO> findAll() {
        return generoRepository.findAll().stream().map(this::mapToDTO).toList();
    }

    @Transactional(readOnly = true)
    public GeneroResponseDTO findById(Long id) {
        return generoRepository.findById(id).map(this::mapToDTO)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Género no encontrado"));
    }

    @Transactional
    public GeneroResponseDTO create(GeneroCreateDTO dto) {
        Genero g = new Genero();
        g.setNombre(dto.nombre());
        return mapToDTO(generoRepository.save(g));       // nombre duplicado -> DataIntegrityViolation -> 409 (handler 4)
    }

    @Transactional
    public GeneroResponseDTO update(Long id, GeneroCreateDTO dto) {
        Genero g = generoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Género no encontrado"));
        g.setNombre(dto.nombre());
        return mapToDTO(generoRepository.save(g));
    }

    @Transactional
    public void delete(Long id) {
        if (!generoRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Género no encontrado");
        }
        generoRepository.deleteById(id);
    }
}
```

```java
// GeneroController.java
@RestController
@RequestMapping("/api/v1/generos")
@RequiredArgsConstructor
public class GeneroController {
    private final GeneroService generoService;

    @GetMapping
    public ResponseEntity<List<GeneroResponseDTO>> getAll() { return ResponseEntity.ok(generoService.findAll()); }

    @GetMapping("/{id}")
    public ResponseEntity<GeneroResponseDTO> getById(@PathVariable Long id) { return ResponseEntity.ok(generoService.findById(id)); }

    @PostMapping
    public ResponseEntity<GeneroResponseDTO> create(@Valid @RequestBody GeneroCreateDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(generoService.create(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<GeneroResponseDTO> update(@PathVariable Long id, @Valid @RequestBody GeneroCreateDTO dto) {
        return ResponseEntity.ok(generoService.update(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        generoService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
```

**SecurityConfig**

```java
.requestMatchers(HttpMethod.GET, "/api/v1/generos/**").permitAll()
.requestMatchers(HttpMethod.POST, "/api/v1/generos").hasRole("ADMIN")
.requestMatchers(HttpMethod.PUT, "/api/v1/generos/*").hasRole("ADMIN")
.requestMatchers(HttpMethod.DELETE, "/api/v1/generos/*").hasRole("ADMIN")
```

**curl:**

```bash
curl -s "$BASE/api/v1/generos"                                                    
curl -s -X POST "$BASE/api/v1/generos" -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -d '{"nombre":"Roguelike"}'                  # 201
curl -i -X POST "$BASE/api/v1/generos" -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -d '{"nombre":"Roguelike"}'                  # 409 (nombre duplicado)
curl -i -X POST "$BASE/api/v1/generos" -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -d '{"nombre":""}'                           # 400 con "fields"
curl -i -X PUT "$BASE/api/v1/generos/1" -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -d '{"nombre":"Roguelite"}'                  # 200
curl -i -X DELETE "$BASE/api/v1/generos/1" -H "Authorization: Bearer $TOKEN"       # 204
```

### 3.5 Atributos enum y boolean
```java
// MODELO
public enum TipoHabitacion { INDIVIDUAL, DOBLE, SUITE }

@Entity
@Table(name = "habitacion")
@Getter @Setter
public class Habitacion {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String numero;
    private BigDecimal precioNoche;

    @Enumerated(EnumType.STRING)          // ENUM: se guarda como texto ("SUITE")
    @Column(nullable = false)
    private TipoHabitacion tipo;

    @Column(nullable = false)             // BOOLEAN primitivo: nunca es null
    private boolean disponible = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hotel_id")
    private Hotel hotel;
}

// DTO ENTRADA
public record HabitacionCreateDTO(
        @NotBlank(message = "El número es obligatorio") String numero,
        @NotNull @Positive BigDecimal precioNoche,
        @NotNull(message = "El tipo es obligatorio") TipoHabitacion tipo,   // @NotNull, no @NotBlank
        Boolean disponible,                                                 // ver sección 3
        @NotNull Long hotelId
) { }

// REPOSITORY
List<Habitacion> findByTipo(TipoHabitacion tipo);
List<Habitacion> findByTipoIn(List<TipoHabitacion> tipos);      // varios valores a la vez
long countByTipo(TipoHabitacion tipo);

// JPQL: el parámetro es el enum; el resultado de la columna también
@Query("SELECT h.tipo, COUNT(h) FROM Habitacion h GROUP BY h.tipo")
List<Object[]> contarPorTipo();               // fila[0] es un TipoHabitacion

// Nativa: la columna es texto, así que aquí el parámetro es String
@Query(value = "SELECT * FROM habitacion WHERE tipo = :tipo", nativeQuery = true)
List<Habitacion> buscarPorTipoNativo(@Param("tipo") String tipo);   // se llama con tipo.name()


List<Habitacion> findByDisponibleTrue();
List<Habitacion> findByHotelIdAndDisponibleTrueOrderByPrecioNocheAsc(Long hotelId);
long countByDisponibleTrue();

// Si prefieres pasarlo como parámetro (mismo método para true y false):
List<Habitacion> findByDisponible(boolean disponible);

// JPQL: el literal booleano va tal cual
@Query("SELECT h FROM Habitacion h WHERE h.hotel.id = :hotelId AND h.disponible = true")
List<Habitacion> libresDelHotel(@Param("hotelId") Long hotelId);

// Actualización masiva: bloquear o liberar todas las habitaciones de un hotel
@Modifying(clearAutomatically = true)
@Transactional
@Query("UPDATE Habitacion h SET h.disponible = :disponible WHERE h.hotel.id = :hotelId")
int cambiarDisponibilidadDelHotel(@Param("hotelId") Long hotelId, @Param("disponible") boolean disponible);


// SPECIFICATION
public static Specification<Habitacion> deTipo(TipoHabitacion tipo) {
    if (tipo == null) return Specification.unrestricted();
    return (root, query, cb) -> cb.equal(root.get("tipo"), tipo);
}

public static Specification<Habitacion> conDisponibilidad(Boolean disponible) {
    if (disponible == null) return Specification.unrestricted();    
    return (root, query, cb) -> cb.equal(root.get("disponible"), disponible);
}

// SERVICE
@Transactional
public HabitacionResponseDTO cambiarDisponibilidad(Long id, boolean disponible) {
    Habitacion h = habitacionRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Habitación no encontrada"));
    h.setDisponible(disponible);
    return mapToDTO(h);                 // mapToDTO usa h.isDisponible()
}


// CONTROLLER
@GetMapping
public ResponseEntity<List<HabitacionResponseDTO>> buscar(
        @RequestParam(required = false) TipoHabitacion tipo,
        @RequestParam(required = false) Boolean disponible) { ... }

// Endpoint útil: que el cliente conozca los valores válidos
@GetMapping("/tipos")
public ResponseEntity<List<String>> tipos() {
    return ResponseEntity.ok(Arrays.stream(TipoHabitacion.values()).map(Enum::name).toList());
}

// patch pq cambia un unico atributo
@PatchMapping("/{id}/disponibilidad")
public ResponseEntity<HabitacionResponseDTO> cambiarDisponibilidad(
        @PathVariable Long id, @RequestParam boolean disponible) {     // primitivo: aquí es obligatorio
    return ResponseEntity.ok(habitacionService.cambiarDisponibilidad(id, disponible));
}

```

## 4. Tests con MockMvc

`MockMvc` **simula** peticiones HTTP: no arranca un servidor real. Patrón de cualquier test: **preparar → actuar → afirmar**.

### Cheatsheet

| Quiero... | Código |
|---|---|
| Preparar un valor | `when(servicio.metodo(...)).thenReturn(x)` |
| Preparar una excepción | `when(...).thenThrow(new ...)` |
| Método `void` | `doNothing().when(servicio).metodo(...)` · `doThrow(...).when(servicio).metodo(...)` |
| Cualquier valor / uno concreto | `any()` · `any(Tipo.class)` · `eq(1L)` (si mezclas, **todos** con matcher) |
| Query param / cabecera | `.param("a","1")` · `.header("Authorization","Bearer x")` |
| Cuerpo JSON | `.contentType(MediaType.APPLICATION_JSON).content(json)` |
| Estado | `status().isOk()` / `isCreated()` / `isNoContent()` / `isBadRequest()` / `isNotFound()` / `isForbidden()` |
| Campo del JSON | `jsonPath("$.titulo").value("Hades")` |
| Elemento de lista / tamaño | `jsonPath("$.content[0].titulo")` · `jsonPath("$.length()").value(2)` |
| Error por campo | `jsonPath("$.fields.precio[0]").value("mensaje")` |
| Comprobar que se llamó / no | `verify(servicio).metodo(...)` · `verify(servicio, never()).metodo(any())` |

## 5. Seguridad

### 5.1 Nuevo rol de usuario con permisos

**Objetivo:** crear el rol `MODERADOR`, que puede **editar** videojuegos (`PUT`) pero **no** borrarlos ni crearlos. Solo `ADMIN` puede crear usuarios con ese rol.

**Clases afectadas:** `RolUsuario` · `SecurityConfig` · (`UsuarioSeed` **o** nuevo endpoint de administración: `CrearUsuarioDTO` + `UsuarioService` + `UsuarioAdminController`) · tests. **`JwtService` y `BdUserDetailsService` no cambian** (el rol se toma de `usuario.getRol().name()` y el token lo vuelca al claim `roles`).

**Paso 1: enum.**

```java
public enum RolUsuario {
    ADMIN,
    USER,
    MODERADOR   
}
```

**Paso 2: SecurityConfig.**:

```java
.requestMatchers(HttpMethod.PUT, "/api/v1/videojuegos/*").hasAnyRole("ADMIN", "MODERADOR")   
.requestMatchers(HttpMethod.DELETE, "/api/v1/videojuegos/*").hasRole("ADMIN")              
```

**Paso 3: cómo crear usuarios con el rol nuevo.** 

**Opción A: seed al arrancar** `UsuarioSeed`:

```java
@Value("${gamevault.moderador.password}")       // pon la propiedad en application-dev-local.yml
private String moderadorPassword;

// dentro de run(...)
if (usuarioRepository.findByUsername("moderador").isEmpty()) {
    Usuario m = new Usuario();
    m.setUsername("moderador");
    m.setPassword(passwordEncoder.encode(moderadorPassword));
    m.setRol(RolUsuario.MODERADOR);
    usuarioRepository.save(m);
}
```

**Opción B: endpoint solo ADMIN** `POST /api/v1/usuarios`:

```java
// security/dto/CrearUsuarioDTO.java
public record CrearUsuarioDTO(
      ...
        @NotNull(message = "El rol es obligatorio") RolUsuario rol
) { }

// security/UsuarioService.java
@Service
@RequiredArgsConstructor
public class UsuarioService {
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public void crear(CrearUsuarioDTO dto) {
        if (usuarioRepository.findByUsername(dto.username()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un usuario con ese nombre");
        }
        Usuario u = new Usuario();
        u.setUsername(dto.username());
        u.setPassword(passwordEncoder.encode(dto.password())); 
        u.setRol(dto.rol());
        usuarioRepository.save(u);
    }
}

// security/UsuarioAdminController.java
@RestController
@RequestMapping("/api/v1/usuarios")
@RequiredArgsConstructor
public class UsuarioAdminController {
    private final UsuarioService usuarioService;

    @Operation(summary = "Crear un usuario con un rol concreto (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Usuario creado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @ApiResponse(responseCode = "409", description = "Ya existe un usuario con ese nombre")
    })
    @PostMapping
    public ResponseEntity<Void> crear(@Valid @RequestBody CrearUsuarioDTO dto) {
        usuarioService.crear(dto);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
```

Regla en `SecurityConfig`:

```java
.requestMatchers(HttpMethod.POST, "/api/v1/usuarios").hasRole("ADMIN")
```
---

### 5.2 Proteger un endpoint concreto

Toda ruta nueva necesita **una regla en `SecurityConfig`** (o caerá en `anyRequest().denyAll()` y dará 403).


| Quiero | Regla |
|---|---|
| Público | `.requestMatchers(HttpMethod.GET, "/api/v1/generos/**").permitAll()` |
| Cualquier usuario autenticado | `.requestMatchers(HttpMethod.GET, "/api/v1/auth/me").authenticated()` |
| Solo un rol | `.requestMatchers(HttpMethod.POST, "/api/v1/generos").hasRole("ADMIN")` |
| Varios roles | `.requestMatchers(HttpMethod.PUT, "/api/v1/generos/*").hasAnyRole("ADMIN", "MODERADOR")` |
| Bloquear todo lo no listado | `.anyRequest().denyAll()` (siempre al final) |


## 6. Gestión de errores: nuevo `@ExceptionHandler`

### 6.1 Procedimiento general

**Clases afectadas:** `GlobalExceptionHandler` (y, si es una excepción propia, la clase de la excepción + el sitio donde se lanza) .


### Test de un handler nuevo (#9)

```java
@Test
void create_DebeDevolver400_CuandoElJsonEstaMalFormado() throws Exception {
    mockMvc.perform(post("/api/v1/videojuegos")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{ esto no es json"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.error").value("Petición inválida"));
}

@Test
void getPorPlataformaNativa_DebeDevolver400_CuandoFaltaElParametro() throws Exception {
    mockMvc.perform(get("/api/v1/videojuegos/por-plataforma-nativa"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Falta el parámetro obligatorio 'plataforma'"));
}
```


## 7. Referencias rápidas

### 7.1 Keywords de métodos derivados

| Keyword | Ejemplo | Equivale a |
|---|---|---|
| *(igualdad)* | `findByTitulo(String t)` | `titulo = ?` |
| `And` / `Or` | `findByEstudioIdAndPrecioLessThan(id, p)` | `estudio_id = ? AND precio < ?` |
| `LessThan` / `LessThanEqual` | `findByPrecioLessThan(p)` | `precio < ?` / `<=` |
| `GreaterThan` / `GreaterThanEqual` | `findByPrecioGreaterThanEqual(p)` | `precio > ?` / `>=` |
| `Between` | `findByPrecioBetween(min, max)` | `precio BETWEEN ? AND ?` |
| `After` / `Before` | `findByFechaLanzamientoAfter(f)` | `fecha > ?` / `<` |
| `Containing` | `findByTituloContaining(t)` | `titulo LIKE %?%` |
| `StartingWith` / `EndingWith` | `findByTituloStartingWith(t)` | `LIKE ?%` / `%?` |
| `IgnoreCase` | `findByTituloContainingIgnoreCase(t)` | sin distinguir mayúsculas |
| `In` / `NotIn` | `findByIdIn(List<Long> ids)` | `id IN (...)` |
| `IsNull` / `IsNotNull` | `findByGeneroIsNull()` | `genero IS NULL` |
| `Not` | `findByPaisNot(p)` | `pais <> ?` |
| `True` / `False` | `findByActivoTrue()` | `activo = true` |
| `OrderBy...Asc/Desc` | `findByPaisOrderByPrecioDesc(p)` | `ORDER BY precio DESC` |
| `TopN` / `FirstN` | `findTop5ByOrderByFechaLanzamientoDesc()` | los 5 más recientes |
| `existsBy...` | `boolean existsByNombre(String n)` | ¿existe alguno? |
| `countBy...` | `long countByEstudioId(Long id)` | `COUNT(*)` |
| `deleteBy...` | `@Transactional void deleteByEstudioId(Long id)` | borrado (necesita transacción) |
| Propiedad de la relación | `findByEstudioPais(String pais)` | `estudio.pais = ?` (join implícito) |
| Con paginación / orden | `Page<Videojuego> findByPais(String p, Pageable pg)` | añade `Pageable` o `Sort` como último parámetro |


### 7.2 Validaciones (Bean Validation) y dónde se ponen

Se ponen en los **componentes del `record` de entrada** y se activan con **`@Valid` en el controller**.

| Anotación | Para | Ejemplo con mensaje |
|---|---|---|
| `@NotNull` | Cualquier objeto no nulo | `@NotNull(message = "El precio es obligatorio")` |
| `@NotBlank` | `String` no nulo ni vacío ni solo espacios | `@NotBlank(message = "El título no puede estar vacío")` |
| `@NotEmpty` | Colección / texto no vacío | `@NotEmpty(message = "Indica al menos un elemento")` |
| `@Size(min, max)` | Longitud de texto o colección | `@Size(max = 150, message = "...")` |
| `@Min` / `@Max` | Enteros | `@Min(1)` |
| `@Positive` / `@PositiveOrZero` | Números | `@PositiveOrZero(message = "No puede ser negativo")` |
| `@DecimalMin` / `@Digits` | `BigDecimal` | `@Digits(integer = 8, fraction = 2)` |
| `@Past` / `@PastOrPresent` / `@Future` | Fechas | `@PastOrPresent(message = "No puede ser futura")` |
| `@Email` | Correo | `@Email` |
| `@Pattern(regexp)` | Formato | `@Pattern(regexp = "^[A-Z]{3}$")` |
| `@Valid` (sobre un campo/lista) | Validar **objetos anidados** | `@NotEmpty @Valid List<VideojuegoDTO> videojuegos` |

### 7.3. Anotaciones de Spring Boot (Controller)

| Anotación | ¿Para qué sirve? | Ejemplo | Truco |
| :--- | :--- | :--- | :--- |
| `@PathVariable` | Recoge un valor de la ruta URL. | `/videojuegos/5` | Dato dentro de la ruta (ID). |
| `@RequestParam` | Recoge parámetros de la URL después de `?`. | `?titulo=Zelda` | Dato después del `?`. |
| `@RequestBody` | Recibe datos del cuerpo de la petición (JSON). | `{"titulo":"Zelda"}` | Datos enviados en JSON. |
| `@Valid` | Valida los datos recibidos según las restricciones del DTO. | `@Valid @RequestBody` | Comprueba que los datos sean válidos. |
|`@ParameterObject`| Agrupa parámetros de búsqueda en un DTO y los muestra correctamente en Swagger.| `@ParameterObject @ModelAttribute EstudioFiltroDTO filtro`



## 8. Diagnóstico de errores típicos

| Síntoma | Causa probable | Solución |
|---|---|---|
| **403** con token de ADMIN en un endpoint nuevo | La ruta no tiene regla en `SecurityConfig` → cae en `denyAll()` | Añade la regla **antes** de `anyRequest()` |
| **401** con token que parecía válido | Token caducado, cabecera mal escrita (`Bearer` + espacio + token) o secreto distinto | Haz login de nuevo; revisa `Authorization: Bearer $TOKEN` |
| `jq: parse error` / `$TOKEN` vacío | El login falló (credenciales/URL) | Ejecuta el login **sin** `jq` y lee la respuesta |
| **500** al omitir un parámetro o mandar JSON roto | Falta un handler (cae en `Exception`) | Receta 6 |
| La app **no arranca**: `No property 'x' found for type` | Nombre de método derivado incorrecto (campo mal escrito) | Revisa nombres de **propiedades Java** |
| La app no arranca: `Using named parameters ... but parameter 'x' not found` | `@Param("x")` no coincide con `:x` | Mismo nombre exacto |
| La app no arranca: `Validation failed for query` | JPQL mal escrito (entidad/campo inexistente) | JPQL usa nombres de **entidad y campo Java** |
| `Unable to locate Attribute with the given name [x]` al **ejecutar** una búsqueda | Campo mal escrito en `root.get("x")` de una Specification | Corrige el nombre; las Specifications fallan en ejecución, no al arrancar |
| `TransactionRequiredException: Executing an update/delete query` | `@Modifying` sin `@Transactional` | Añade `@Transactional` (sin `readOnly`) |
| Tras un `@Modifying` ves datos antiguos | Caché de primer nivel de Hibernate | `@Modifying(clearAutomatically = true)` |
| `column "x" is of type jsonb but expression is of type character varying` | Falta `@JdbcTypeCode(SqlTypes.JSON)` + `columnDefinition = "jsonb"`, o falta `CAST(:p AS jsonb)` en nativa | Añade las anotaciones / el `CAST` |
| Error con el operador `?` de JSONB en una nativa | Choca con parámetros posicionales de JDBC | Usa `jsonb_exists(col, clave)` |
| `LazyInitializationException` | Acceso a una relación lazy fuera de la transacción | Mapea a DTO **dentro** del service (`@Transactional`) |
| JSON infinito / error de serialización al devolver una entidad | Relaciones bidireccionales `Estudio ↔ Videojuego` | **Nunca** devuelvas entidades: usa DTOs |
| La columna nueva no aparece / la restricción antigua sigue | `ddl-auto: update` solo **añade**; no modifica columnas ni restricciones existentes | Migración manual (`ALTER TABLE`) o recrear en dev |
| **409** al crear un usuario con rol nuevo | Restricción `CHECK` antigua en la columna `rol` | Receta 5.1 (aviso del Paso 1) |
| `data.sql` no se ejecuta | `spring.sql.init.mode: never` | `always` + `defer-datasource-initialization: true` |
| `@WebMvcTest`: `No qualifying bean of type ...` | El controller depende de un bean que no se ha mockeado | Añade `@MockitoBean` de esa dependencia |
| Test de 403 que pasa "sin querer" | La ruta cae en `denyAll()` en vez de en la regla de rol | Usa una ruta cubierta por la regla (`/videojuegos/1`, no `/videojuegos`) |
| El test falla tras añadir un campo a un `record` | Los constructores `new XDTO(...)` ya no encajan | Añade el argumento nuevo en todos los tests |
| Swagger muestra un único cuadro JSON para los filtros | Falta `@ParameterObject` | Añádelo al parámetro del controller |
| Fecha en parámetro de URL da 400 | Formato no ISO sin `@DateTimeFormat` | `@DateTimeFormat(iso = DateTimeFormat.ISO.DATE)` y envía `2020-01-01` |
| `curl` en Windows con JSON falla | Comillas de CMD/PowerShell | `curl.exe` + `-d @body.json` |


## 9 Tarea → ficheros a tocar (resumen)

| Tarea | Entidad | Repository | DTO(s) | Specs | Service | Controller | SecurityConfig | Handler | Test | `data.sql` |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Consulta derivada | | ✔ | | | ✔ | ✔ | (si ruta nueva) | | ✔ | |
| Endpoint con Specification | | | | ✔ | ✔ | ✔ | (si ruta nueva) | | ✔ | |
| Filtro nuevo en listado paginado | | | `FiltroDTO` | ✔ | ✔ | (no) | | | ✔ | |
| JPQL / nativa | | ✔ | (si devuelve DTO) | | ✔ | ✔ | (si ruta nueva) | | ✔ | |
| `@Modifying` | | ✔ | | | ✔ | ✔ | **✔ (escritura)** | | ✔ | |
| Atributo normal | ✔ | | Create + Response | | ✔ (map/create/update) | | | | ✔ | ✔ |
| Atributo JSONB | ✔ | | Create + Response | | ✔ | | | | ✔ | ✔ (`::jsonb`) |
| Filtro por JSONB | | ✔ (nativa) | `FiltroDTO` | ✔ | ✔ | ✔ | | | ✔ | |
| Entidad nueva (CRUD) | ✔ | ✔ | Create + Response | | ✔ | ✔ | **✔ (4 reglas)** | | ✔ | ✔ |
| Rol nuevo | | | (`CrearUsuarioDTO`) | | (`UsuarioService`) | (admin) | **✔** | | ✔ | |
| Handler nuevo | | | | | (si excepción propia) | | | **✔** | ✔ | |