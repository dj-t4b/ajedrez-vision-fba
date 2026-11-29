package bo.utb.ajedrez.torneo;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "torneo")
public class Torneo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nombre;

    /** Por ejemplo: Absoluto, Sub-14, Femenino. */
    @Column(length = 60)
    private String categoria;

    @Column(length = 80)
    private String ciudad;

    @Column(name = "fecha_inicio")
    private LocalDate fechaInicio;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn = LocalDateTime.now();

    /** Ritmo de juego, p. ej. 90+30 (minutos + segundos de incremento); null = sin relojes. */
    @Column(length = 20)
    private String ritmo;

    /** Vinculación de celulares abierta: hash del PIN y hasta cuándo vale. */
    @Column(name = "vinculacion_pin_hash", length = 64)
    private String vinculacionPinHash;

    @Column(name = "vinculacion_vence_en")
    private LocalDateTime vinculacionVenceEn;

    public Long getId() { return id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getCategoria() { return categoria; }
    public void setCategoria(String categoria) { this.categoria = categoria; }
    public String getCiudad() { return ciudad; }
    public void setCiudad(String ciudad) { this.ciudad = ciudad; }
    public LocalDate getFechaInicio() { return fechaInicio; }
    public void setFechaInicio(LocalDate fechaInicio) { this.fechaInicio = fechaInicio; }
    public String getRitmo() { return ritmo; }
    public void setRitmo(String ritmo) { this.ritmo = ritmo; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
    public String getVinculacionPinHash() { return vinculacionPinHash; }
    public void setVinculacionPinHash(String h) { this.vinculacionPinHash = h; }
    public LocalDateTime getVinculacionVenceEn() { return vinculacionVenceEn; }
    public void setVinculacionVenceEn(LocalDateTime v) { this.vinculacionVenceEn = v; }
}
