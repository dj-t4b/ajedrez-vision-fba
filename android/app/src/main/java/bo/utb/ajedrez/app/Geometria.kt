package bo.utb.ajedrez.app

import kotlin.math.hypot

/** Cálculos geométricos puros (sin Android ni OpenCV) para poder probarlos en la JVM. */
object Geometria {

    data class P(val x: Double, val y: Double)

    /** Lado del tablero enderezado más cercano a la cámara (a8 arriba a la izquierda). */
    enum class Lado { ARRIBA, DERECHA, ABAJO, IZQUIERDA }

    /**
     * Con la cámara inclinada, el borde del tablero más cercano se ve más largo en la imagen.
     * @param esquinas en orden a8, h8, h1, a1 (coordenadas de la imagen)
     */
    fun ladoCercano(esquinas: List<P>): Lado {
        val (a8, h8, h1, a1) = esquinas
        val largos = mapOf(
            Lado.ARRIBA to dist(a8, h8),
            Lado.DERECHA to dist(h8, h1),
            Lado.ABAJO to dist(h1, a1),
            Lado.IZQUIERDA to dist(a1, a8),
        )
        return largos.maxBy { it.value }.key
    }

    /**
     * Zona de cada casilla (fracciones x0, y0, x1, y1 de la casilla enderezada) donde apoya la base
     * de la pieza: el centro, corrido un poco hacia la cámara. Con la cámara inclinada cada pieza se
     * recuesta alejándose de la cámara, así que tapa la casilla de atrás; y la pieza de la casilla de
     * delante tapa el borde cercano de esta. Por eso no sirve el borde: la base queda en el centro.
     */
    fun zonaBase(lado: Lado): DoubleArray = when (lado) {
        Lado.ABAJO -> doubleArrayOf(0.3, 0.4, 0.7, 0.8)
        Lado.ARRIBA -> doubleArrayOf(0.3, 0.2, 0.7, 0.6)
        Lado.IZQUIERDA -> doubleArrayOf(0.2, 0.3, 0.6, 0.7)
        Lado.DERECHA -> doubleArrayOf(0.4, 0.3, 0.8, 0.7)
    }

    /**
     * Ancho del marco a cada lado del tablero enderezado: busca los márgenes (a, b) con los que 9 líneas
     * entre a y largo-b caen sobre los bordes de las casillas.
     * Si el contorno exterior no calzó exacto, queda algo de perspectiva y las casillas se achican hacia un
     * lado; con paso fijo el ajuste se iba a la franja de coordenadas del marco. Por eso las líneas siguen
     * una proyección 1D; t mide cuánto se achican (1 = paso fijo, se prueba primero).
     * @param perfil fuerza de borde acumulada en cada posición (columna o fila) del tablero enderezado
     * @return margen inicial y final, en píxeles
     */
    fun ajustarLineas(perfil: DoubleArray, maxMargen: Int): Pair<Int, Int> {
        val n = perfil.size
        val p = suavizar(perfil)
        val razones = (listOf(0) + (1..14).flatMap { listOf(it, -it) }).map { Math.pow(1.05, it.toDouble()) } // 0,5..2
        var mejor = Triple(0, 0, Double.NEGATIVE_INFINITY)
        for (t in razones) for (a in 0 until maxMargen) for (b in 0 until maxMargen) {
            val largo = n - 1.0 - a - b
            val puntaje = (0..8).sumOf { k -> p[Math.round(a + largo * k * t / (k * t + 8 - k)).toInt()] }
            if (puntaje > mejor.third) mejor = Triple(a, b, puntaje)
        }
        return mejor.first to mejor.second
    }

    /** Suavizado triangular: tolera líneas a 1-2 px pero mantiene el máximo en la línea exacta. */
    private fun suavizar(perfil: DoubleArray): DoubleArray {
        val n = perfil.size
        return DoubleArray(n) { i -> (-2..2).sumOf { d -> if (i + d in 0 until n) perfil[i + d] * (3 - Math.abs(d)) else 0.0 } }
    }

    /**
     * Ubica las líneas [lineas] de un eje del tablero enderezado: cada una es el borde más fuerte a menos de
     * 0,3 casilla de donde la puso la homografía actual.
     * @param perfil fuerza de borde en cada posición del eje
     * @param inicio posición (px) donde la homografía puso el borde del tablero
     * @param casilla lado de la casilla enderezada (px)
     * @return posición de cada línea en casillas (índice k = línea k), o null si los pasos no parecen de un tablero
     */
    fun lineasReales(perfil: DoubleArray, inicio: Int, casilla: Int, lineas: IntRange): DoubleArray? {
        val p = suavizar(perfil)
        val tol = (0.3 * casilla).toInt()
        val pos = IntArray(9) { k ->
            val e = inicio + k * casilla
            (maxOf(e - tol, 0)..minOf(e + tol, p.size - 1)).maxBy { p[it] }
        }
        val pasos = (lineas.first until lineas.last).map { pos[it + 1] - pos[it] }
        if (pasos.any { it !in (0.6 * casilla).toInt()..(1.4 * casilla).toInt() }) return null
        return DoubleArray(9) { (pos[it] - inicio).toDouble() / casilla }
    }

    /** Columnas (líneas 1..7) y filas (líneas 2..6) que se ven siempre en la posición inicial: el centro vacío. */
    val COLUMNAS_CENTRO = 1..7
    val FILAS_CENTRO = 2..6

    /**
     * Cruces medidos de las líneas del centro vacío del tablero enderezado (en casillas), junto con donde
     * deberían estar. Cada línea se midió en dos franjas, así que puede venir inclinada:
     * columna k pasa por x = c3[k] en y = 3 y por c5[k] en y = 5; fila k pasa por y = f2[k] en x = 2 y f6[k] en x = 6.
     * @return pares (medido, ideal) para ajustar una homografía
     */
    fun crucesCentro(c3: DoubleArray, c5: DoubleArray, f2: DoubleArray, f6: DoubleArray): List<Pair<P, P>> =
        COLUMNAS_CENTRO.flatMap { c ->
            FILAS_CENTRO.map { f ->
                var x = c.toDouble(); var y = f.toDouble()
                repeat(4) { // las inclinaciones son chicas: converge en pocos pasos
                    x = c3[c] + (c5[c] - c3[c]) * (y - 3) / 2
                    y = f2[f] + (f6[f] - f2[f]) * (x - 2) / 4
                }
                P(x, y) to P(c.toDouble(), f.toDouble())
            }
        }

    /** Ordena 4 puntos como arriba-izq, arriba-der, abajo-der, abajo-izq. */
    fun ordenar(ps: List<P>): List<P> = listOf(
        ps.minBy { it.x + it.y }, ps.minBy { it.y - it.x }, ps.maxBy { it.x + it.y }, ps.maxBy { it.y - it.x },
    )

    /*
     * Detección automática en la posición inicial. Se trabaja sobre un tablero enderezado "candidato"
     * de 8x8 casillas (índice = fila * 8 + columna); las filas van en la dirección de las filas del
     * ajedrez (1..8), pero todavía no se sabe de qué lado están las blancas ni dónde está la columna a.
     */

    /**
     * Qué tan bien encaja el candidato con la posición inicial: las filas 0, 1, 6 y 7 tienen piezas
     * (mucha textura, desviación alta) y las 4 del centro están vacías (lisas).
     * @param desviacion desviación estándar de gris de cada casilla
     */
    fun puntajeInicial(desviacion: DoubleArray): Double {
        fun fila(f: Int) = (0 until 8).sumOf { desviacion[f * 8 + it] } / 8
        return (fila(0) + fila(1) + fila(6) + fila(7)) / 4 - (fila(2) + fila(3) + fila(4) + fila(5)) / 4
    }

    /**
     * Ubica a8, h8, h1, a1 entre las esquinas del candidato (0 = arriba-izq, 1 = arriba-der,
     * 2 = abajo-der, 3 = abajo-izq) en la posición inicial:
     * - las blancas están del lado de las filas más claras (piezas blancas);
     * - a1 es la esquina oscura de ese lado, y el color de cada esquina sale de la paridad de las
     *   32 casillas vacías del centro (a1 y h8 son casillas oscuras).
     * @param medias gris medio de cada casilla
     * @return índices de esquina del candidato para a8, h8, h1, a1
     */
    fun orientar(medias: DoubleArray): IntArray {
        fun fila(f: Int) = (0 until 8).sumOf { medias[f * 8 + it] } / 8
        val blancasAbajo = fila(6) + fila(7) > fila(0) + fila(1)
        var pares = 0.0
        var impares = 0.0
        for (f in 2..5) for (c in 0..7) if ((f + c) % 2 == 0) pares += medias[f * 8 + c] else impares += medias[f * 8 + c]
        // (fila + columna) par incluye las esquinas 0 (0,0) y 2 (7,7); si esas casillas son claras, las oscuras son 1 y 3
        val oscuras = if (pares > impares) listOf(1, 3) else listOf(0, 2)
        val ladoBlancas = if (blancasAbajo) listOf(2, 3) else listOf(0, 1)
        val a1 = oscuras.first { it in ladoBlancas }
        val h1 = ladoBlancas.first { it != a1 }
        val a8 = vecinaVertical(a1)
        val h8 = vecinaVertical(h1)
        return intArrayOf(a8, h8, h1, a1)
    }

    /** Esquina del otro extremo de la misma columna: 0↔3, 1↔2. */
    private fun vecinaVertical(e: Int) = 3 - e

    private fun dist(a: P, b: P) = hypot(a.x - b.x, a.y - b.y)
}
