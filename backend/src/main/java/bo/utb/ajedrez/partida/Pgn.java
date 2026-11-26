package bo.utb.ajedrez.partida;

import java.time.format.DateTimeFormatter;

/** Archivo PGN de una partida, con los encabezados estándar (Seven Tag Roster). */
public final class Pgn {
    private Pgn() {}

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("yyyy.MM.dd");

    public static String archivo(Partida p) {
        var t = p.getTorneo();
        String evento = t.getCategoria() == null ? t.getNombre() : t.getNombre() + " - " + t.getCategoria();
        StringBuilder sb = new StringBuilder();
        tag(sb, "Event", evento);
        tag(sb, "Site", t.getCiudad() == null ? "?" : t.getCiudad() + " BOL");
        tag(sb, "Date", FECHA.format(p.getCreadaEn()));
        tag(sb, "Round", p.getRonda() == null ? "?" : String.valueOf(p.getRonda()));
        tag(sb, "White", p.getBlancas());
        tag(sb, "Black", p.getNegras());
        tag(sb, "Result", p.getResultado());
        if (p.getMesa() != null) tag(sb, "Board", String.valueOf(p.getMesa()));
        sb.append('\n');
        // Movimientos en líneas de hasta 80 caracteres, como recomienda el estándar
        StringBuilder linea = new StringBuilder();
        for (String palabra : PartidaService.pgn(p).split(" ")) {
            if (linea.length() + palabra.length() + 1 > 80) {
                sb.append(linea.toString().strip()).append('\n');
                linea.setLength(0);
            }
            linea.append(palabra).append(' ');
        }
        return sb.append(linea.toString().strip()).append("\n\n").toString();
    }

    public static String nombreArchivo(Partida p) {
        String base = (p.getBlancas() + "-" + p.getNegras()).replaceAll("[^\\p{L}\\p{N}-]+", "_");
        return base + (p.getRonda() == null ? "" : "-r" + p.getRonda()) + ".pgn";
    }

    private static void tag(StringBuilder sb, String nombre, String valor) {
        sb.append('[').append(nombre).append(" \"").append(valor.replace("\\", "\\\\").replace("\"", "\\\"")).append("\"]\n");
    }
}
