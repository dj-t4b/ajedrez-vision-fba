package bo.utb.ajedrez.partida;

import bo.utb.ajedrez.partida.PartidaDtos.PartidaDetalle;
import bo.utb.ajedrez.partida.PartidaDtos.PartidaResumen;
import bo.utb.ajedrez.torneo.TorneoService;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

/**
 * Visor público de solo lectura: cualquiera (jugadores, público, jurado) sigue las partidas en vivo sin
 * iniciar sesión. No expone usuarios, equipos, celulares, correcciones ni auditoría.
 */
@RestController
@RequestMapping("/api/v1/publico")
@Transactional(readOnly = true)
@SecurityRequirements
@Tag(name = "Visor público", description = "Torneos y partidas en vivo, sin iniciar sesión")
public class PublicoController {

    public record TorneoPublico(Long id, String nombre, String categoria, String ciudad, LocalDate fechaInicio, long enCurso) {}
    /** Jugada sin datos internos (sin quién la registró ni su confianza). */
    public record JugadaPublica(int numero, String san, String uci, String fenResultante, java.time.LocalDateTime registradaEn) {}
    public record PartidaPublica(PartidaResumen partida, List<JugadaPublica> jugadas, String pgn) {}

    private final TorneoService torneos;
    private final PartidaService partidas;

    public PublicoController(TorneoService torneos, PartidaService partidas) {
        this.torneos = torneos;
        this.partidas = partidas;
    }

    @GetMapping("/torneos")
    public List<TorneoPublico> torneos() {
        return torneos.todos().stream().map(t -> {
            long enCurso = partidas.listar(Partida.Estado.EN_CURSO, t.getId()).size();
            return new TorneoPublico(t.getId(), t.getNombre(), t.getCategoria(), t.getCiudad(), t.getFechaInicio(), enCurso);
        }).toList();
    }

    /** Partidas de un torneo, ordenadas por mesa: la galería del visor. */
    @GetMapping("/torneos/{id}/partidas")
    public List<PartidaResumen> partidasDelTorneo(@PathVariable Long id, @RequestParam(required = false) Partida.Estado estado) {
        torneos.buscar(id);
        return partidas.listar(estado, id).stream()
                .sorted((a, b) -> Integer.compare(a.getMesa() == null ? 999 : a.getMesa(), b.getMesa() == null ? 999 : b.getMesa()))
                .map(PartidaResumen::de).toList();
    }

    @GetMapping("/partidas/{id}")
    public PartidaPublica partida(@PathVariable Long id) {
        PartidaDetalle d = partidas.detalle(id);
        return new PartidaPublica(d.partida(),
                d.jugadas().stream().map(j -> new JugadaPublica(j.numero(), j.san(), j.uci(), j.fenResultante(), j.registradaEn())).toList(),
                d.pgn());
    }

    @GetMapping("/partidas/{id}/pgn")
    public ResponseEntity<byte[]> pgn(@PathVariable Long id) {
        Partida p = partidas.buscar(id);
        return ResponseEntity.ok()
                .contentType(new MediaType("application", "x-chess-pgn", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(Pgn.nombreArchivo(p), StandardCharsets.UTF_8).build().toString())
                .body(Pgn.archivo(p).getBytes(StandardCharsets.UTF_8));
    }
}
