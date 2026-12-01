package bo.utb.ajedrez.dispositivo;

import bo.utb.ajedrez.partida.Jugada;
import bo.utb.ajedrez.partida.Partida;
import bo.utb.ajedrez.partida.PartidaDtos.JugadaRequest;
import bo.utb.ajedrez.partida.PartidaDtos.PartidaDetalle;
import bo.utb.ajedrez.partida.PartidaDtos.ResultadoRequest;
import bo.utb.ajedrez.partida.PartidaService;
import bo.utb.ajedrez.comun.ReglaNegocioException;
import bo.utb.ajedrez.torneo.Acceso;
import bo.utb.ajedrez.torneo.Acceso.Permiso;
import bo.utb.ajedrez.torneo.TorneoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Celulares de las mesas. Las rutas /api/dispositivo/** las usa el celular con su token
 * (cabecera X-Dispositivo, sin cuenta de usuario); el resto, la web.
 */
@RestController
@Transactional
@Tag(name = "Celulares", description = "Vinculación de celulares a las mesas y registro de jugadas desde la cámara")
public class DispositivoController {

    public record VincularRequest(@NotBlank @Pattern(regexp = "^\\d{6}$", message = "debe tener 6 dígitos") String pin) {}
    public record VincularResponse(String token, String codigo, int mesa, String torneo) {}
    public record EstadoResponse(String codigo, int mesa, String torneo, PartidaDetalle partida) {}
    public record JugadaCamara(@NotBlank @Pattern(regexp = "^[a-h][1-8][a-h][1-8][qrbn]?$") String uci,
                               @DecimalMin("0.0") @DecimalMax("1.0") Double confianza) {}
    /** @param deteccion BUSCANDO, DETECTADO, LEYENDO o DESCONECTADO (sin noticias hace más de 10 s) */
    public record DispositivoResponse(Long id, String codigo, int mesa, Long torneoId, String torneo,
                                      LocalDateTime vinculadoEn, LocalDateTime ultimoContacto, String deteccion) {
        static DispositivoResponse de(Dispositivo d) {
            var u = d.getUltimoContacto();
            boolean conectado = u != null && u.isAfter(LocalDateTime.now().minusSeconds(10));
            return new DispositivoResponse(d.getId(), d.getCodigo(), d.getMesa(), d.getTorneo().getId(), d.getTorneo().getNombre(),
                    d.getVinculadoEn(), u, conectado && d.getDeteccion() != null ? d.getDeteccion() : "DESCONECTADO");
        }
    }
    /** @param torneoId para pasar el celular a otro torneo (opcional) */
    public record MesaRequest(@Positive int mesa, Long torneoId) {}

    private final DispositivoService service;
    private final PartidaService partidas;
    private final Acceso acceso;
    private final TorneoService torneos;

    public DispositivoController(DispositivoService service, PartidaService partidas, Acceso acceso, TorneoService torneos) {
        this.service = service;
        this.partidas = partidas;
        this.acceso = acceso;
        this.torneos = torneos;
    }

    // ---- Desde el celular ----

    @PostMapping("/api/v1/dispositivo/vincular")
    @SecurityRequirements
    @Operation(summary = "Vincular un celular con el PIN (o el QR) del torneo")
    public VincularResponse vincular(@Valid @RequestBody VincularRequest req) {
        var v = service.vincular(req.pin());
        Dispositivo d = v.dispositivo();
        return new VincularResponse(v.token(), d.getCodigo(), d.getMesa(), d.getTorneo().getNombre());
    }

    @GetMapping("/api/v1/dispositivo/estado")
    @SecurityRequirements
    @Operation(summary = "Mesa del celular y la partida en curso en ella")
    public EstadoResponse estado(@RequestHeader(value = "X-Dispositivo", required = false) String token,
                                 @RequestParam(required = false) String deteccion) {
        Dispositivo d = service.autenticar(token);
        if (deteccion != null && deteccion.matches("BUSCANDO|DETECTADO|LEYENDO")) d.setDeteccion(deteccion);
        PartidaDetalle p = partidas.enCurso(d.getTorneo().getId(), d.getMesa()).map(partidas::aDetalle).orElse(null);
        return new EstadoResponse(d.getCodigo(), d.getMesa(), d.getTorneo().getNombre(), p);
    }

    @PostMapping("/api/v1/dispositivo/jugadas")
    @SecurityRequirements
    @Operation(summary = "Registrar la jugada que dedujo la cámara")
    public PartidaDetalle jugada(@RequestHeader(value = "X-Dispositivo", required = false) String token,
                                 @Valid @RequestBody JugadaCamara req) {
        Dispositivo d = service.autenticar(token);
        return partidas.registrarJugada(actual(d).getId(), new JugadaRequest(req.uci(), Jugada.Origen.VISION, req.confianza()), d.etiqueta());
    }

    @DeleteMapping("/api/v1/dispositivo/jugadas/ultima")
    @SecurityRequirements
    public PartidaDetalle deshacer(@RequestHeader(value = "X-Dispositivo", required = false) String token) {
        return partidas.deshacerUltima(actual(service.autenticar(token)).getId());
    }

    @PostMapping("/api/v1/dispositivo/resultado")
    @SecurityRequirements
    @Operation(summary = "Terminar la partida de la mesa con un resultado")
    public PartidaDetalle terminar(@RequestHeader(value = "X-Dispositivo", required = false) String token,
                                   @Valid @RequestBody ResultadoRequest req) {
        return partidas.finalizar(actual(service.autenticar(token)).getId(), req.resultado());
    }

    @DeleteMapping("/api/v1/dispositivo")
    @SecurityRequirements
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "El celular se desvincula solo", description = "No se permite con una partida iniciada en curso en su mesa")
    public void desvincularse(@RequestHeader(value = "X-Dispositivo", required = false) String token) {
        Dispositivo d = service.autenticar(token);
        boolean jugando = partidas.enCurso(d.getTorneo().getId(), d.getMesa()).map(p -> p.getIniciadaEn() != null).orElse(false);
        if (jugando) throw new ReglaNegocioException("La mesa " + d.getMesa() + " tiene una partida en curso; termínela antes de desvincular");
        service.desvincular(d.getId());
    }

    private Partida actual(Dispositivo d) {
        return partidas.enCurso(d.getTorneo().getId(), d.getMesa())
                .orElseThrow(() -> new ReglaNegocioException("No hay una partida en curso en la mesa " + d.getMesa()));
    }

    // ---- Desde la web ----

    @GetMapping("/api/v1/torneos/{id}/dispositivos")
    public List<DispositivoResponse> listar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        acceso.exigir(jwt, id, Permiso.VER);
        return service.delTorneo(id).stream().map(DispositivoResponse::de).toList();
    }

    @GetMapping("/api/v1/dispositivos")
    @Operation(summary = "Todos los celulares de los torneos que ve quien consulta")
    public List<DispositivoResponse> todos(@AuthenticationPrincipal Jwt jwt) {
        return service.todos().stream().filter(d -> acceso.puede(jwt, d.getTorneo().getId(), Permiso.VER))
                .map(DispositivoResponse::de).toList();
    }

    @PutMapping("/api/v1/dispositivos/{id}/mesa")
    @Operation(summary = "Cambiar la mesa del celular y, opcionalmente, su torneo")
    public DispositivoResponse cambiarMesa(@PathVariable Long id, @Valid @RequestBody MesaRequest req, @AuthenticationPrincipal Jwt jwt) {
        acceso.exigir(jwt, service.buscar(id).getTorneo().getId(), Permiso.GESTIONAR_PARTIDAS);
        if (req.torneoId() != null) acceso.exigir(jwt, req.torneoId(), Permiso.GESTIONAR_PARTIDAS);
        return DispositivoResponse.de(service.mover(id, req.torneoId() == null ? null : torneos.buscar(req.torneoId()), req.mesa()));
    }

    @DeleteMapping("/api/v1/dispositivos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desvincular(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        // Solo el árbitro principal (o su adjunto) y el administrador: el árbitro no, ni en sus mesas
        acceso.exigir(jwt, service.buscar(id).getTorneo().getId(), Permiso.GESTIONAR_PARTIDAS);
        service.desvincular(id);
    }
}
