package bo.utb.ajedrez.app

import android.graphics.Bitmap
import android.util.Log
import bo.utb.ajedrez.app.Geometria.P
import org.opencv.android.Utils
import org.opencv.calib3d.Calib3d
import org.opencv.core.CvType
import org.opencv.core.MatOfPoint
import org.opencv.core.Scalar
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfDouble
import org.opencv.core.MatOfInt
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

/** Visión por computadora en el dispositivo con OpenCV. */
object Vision {

    private const val LADO = 480          // tablero enderezado de 480x480 px: casillas de 60 px
    private const val CASILLA = LADO / 8
    private const val MARGEN = CASILLA / 2   // alrededor del tablero al afinar las esquinas ([refinarEsquinas])
    private const val ANCHO_BUSQUEDA = 800.0 // la búsqueda del tablero se hace sobre una imagen reducida

    /**
     * Ubica un tablero estándar en la posición inicial, sin marcadores:
     * 1. contorno exterior: el cuadrilátero convexo más grande de la imagen (el marco contra la mesa);
     * 2. se endereza ese contorno y se busca el ancho del marco a cada lado con el que 9 líneas
     *    igualmente espaciadas calzan con los bordes de las casillas;
     * 3. con las piezas se decide en qué eje están las filas, de qué lado están las blancas y
     *    dónde está la columna a ([Geometria.orientar]);
     * 4. se afinan las esquinas con las casillas del centro vacío ([refinarEsquinas]).
     * @return esquinas a8, h8, h1, a1 en coordenadas de la foto, o null si no se encontró
     */
    fun buscarTablero(foto: Bitmap): List<P>? {
        val gris = aGris(foto)
        val escala = ANCHO_BUSQUEDA / gris.cols()
        val chico = Mat()
        Imgproc.resize(gris, chico, Size(), escala, escala, Imgproc.INTER_AREA)
        try {
            val exterior = contornoExterior(chico) ?: return null.also { Log.i("Ajedrez", "búsqueda: sin contorno exterior") }
            val juego = areaDeJuego(chico, exterior).map { P(it.x / escala, it.y / escala) }

            // Filas en un eje u otro: el candidato girado 90° es la misma lista de esquinas rotada una posición
            var esquinas = juego
            var (medias, desv) = estadisticas(enderezarGris(gris, esquinas), liberar = true)
            val girado = juego.drop(1) + juego.first()
            val (mediasG, desvG) = estadisticas(enderezarGris(gris, girado), liberar = true)
            if (Geometria.puntajeInicial(desvG) > Geometria.puntajeInicial(desv)) {
                esquinas = girado; medias = mediasG; desv = desvG
            }
            if (Geometria.puntajeInicial(desv) <= 0) { // no parece la posición inicial
                Log.i("Ajedrez", "búsqueda: no parece la posición inicial (puntaje ${Geometria.puntajeInicial(desv)})")
                return null
            }
            return refinarEsquinas(gris, Geometria.orientar(medias).map { esquinas[it] })
        } finally {
            gris.release(); chico.release()
        }
    }

    /** [refinarEsquinas] sobre una foto: para la calibración a mano, donde el dedo no es preciso. */
    fun refinar(foto: Bitmap, esquinas: List<P>): List<P> {
        val gris = aGris(foto)
        return refinarEsquinas(gris, esquinas).also { gris.release() }
    }

    /**
     * Afina las esquinas a8, h8, h1, a1 con las casillas del centro, vacías en la posición inicial. Endereza con
     * media casilla de margen, mide las columnas 1..7 en las filas 3 a 6 y las filas 2..6 a lo ancho (dos franjas
     * por eje, así cada línea puede venir inclinada) y ajusta una homografía con esos 35 cruces. El tablero es
     * plano, así que con las esquinas correctas calzan todas las líneas, también las de las filas con piezas y la
     * del borde, sin confundirlas con la franja de coordenadas del marco. Si algo no cuadra, deja las esquinas.
     */
    private fun refinarEsquinas(gris: Mat, inicial: List<P>): List<P> {
        var esquinas = inicial
        repeat(3) { vuelta ->
            val l = LADO.toDouble()
            val m = MARGEN.toDouble()
            val destino = MatOfPoint2f(Point(m, m), Point(m + l, m), Point(m + l, m + l), Point(m, m + l))
            val h = Imgproc.getPerspectiveTransform(puntos(esquinas), destino)
            val plano = Mat()
            Imgproc.warpPerspective(gris, plano, h, Size(l + 2 * m, l + 2 * m))
            Imgproc.GaussianBlur(plano, plano, Size(5.0, 5.0), 0.0)
            fun lineas(franja: Mat, vertical: Boolean) = Geometria.lineasReales(
                if (vertical) perfil(franja, dx = 1, dy = 0, eje = 0) else perfil(franja, dx = 0, dy = 1, eje = 1),
                MARGEN, CASILLA, if (vertical) Geometria.COLUMNAS_CENTRO else Geometria.FILAS_CENTRO,
            ).also { franja.release() }
            fun desde(casilla: Int) = MARGEN + casilla * CASILLA + 5
            fun hasta(casilla: Int) = MARGEN + casilla * CASILLA - 5
            val c3 = lineas(plano.submat(desde(2), hasta(4), 0, plano.cols()), vertical = true)
            val c5 = lineas(plano.submat(desde(4), hasta(6), 0, plano.cols()), vertical = true)
            val f2 = lineas(plano.submat(0, plano.rows(), desde(0), hasta(4)), vertical = false)
            val f6 = lineas(plano.submat(0, plano.rows(), desde(4), hasta(8)), vertical = false)
            plano.release()
            if (c3 == null || c5 == null || f2 == null || f6 == null) {
                Log.i("Ajedrez", "refinar: no se ven las líneas del centro (vuelta $vuelta)")
                h.release(); destino.release()
                return esquinas
            }
            val cruces = Geometria.crucesCentro(c3, c5, f2, f6)
            val ideal = MatOfPoint2f(*cruces.map { Point(it.second.x, it.second.y) }.toTypedArray())
            val medido = MatOfPoint2f(*cruces.map { Point(it.first.x, it.first.y) }.toTypedArray())
            val g = Calib3d.findHomography(ideal, medido) // casillas ideales -> casillas medidas del plano
            ideal.release(); medido.release()
            if (g.empty()) { h.release(); destino.release(); return esquinas }
            // esquinas ideales -> plano medido (px) -> foto
            val enPlano = proyectar(g, listOf(Point(0.0, 0.0), Point(8.0, 0.0), Point(8.0, 8.0), Point(0.0, 8.0)))
                .map { Point(m + it.x * CASILLA, m + it.y * CASILLA) }
            val inversa = h.inv()
            val nuevas = proyectar(inversa, enPlano)
            g.release(); h.release(); inversa.release(); destino.release()
            val movimiento = nuevas.zip(esquinas).maxOf { (a, b) -> Math.hypot(a.x - b.x, a.y - b.y) }
            Log.i("Ajedrez", "refinar: vuelta $vuelta, las esquinas se mueven %.1f px".format(movimiento))
            esquinas = nuevas
            if (movimiento < 1.0) return esquinas
        }
        return esquinas
    }

    /** El cuadrilátero convexo más grande (al menos 8 % de la imagen), en orden TL, TR, BR, BL. */
    private fun contornoExterior(gris: Mat): List<P>? {
        val bordes = Mat()
        Imgproc.GaussianBlur(gris, bordes, Size(5.0, 5.0), 0.0)
        Imgproc.Canny(bordes, bordes, 50.0, 150.0)
        Imgproc.dilate(bordes, bordes, Mat.ones(3, 3, CvType.CV_8U))
        val contornos = mutableListOf<MatOfPoint>()
        Imgproc.findContours(bordes, contornos, Mat(), Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)
        bordes.release()
        val minimo = 0.08 * gris.rows() * gris.cols()
        fun cuadrilatero(puntosContorno: Array<Point>, tolerancia: Double): List<P>? {
            val c2 = MatOfPoint2f(*puntosContorno)
            val aprox = MatOfPoint2f()
            Imgproc.approxPolyDP(c2, aprox, tolerancia * Imgproc.arcLength(c2, true), true)
            val pts = aprox.toArray()
            val ok = pts.size == 4 && Imgproc.isContourConvex(MatOfPoint(*pts)) && Imgproc.contourArea(aprox) > minimo
            c2.release(); aprox.release()
            return if (ok) Geometria.ordenar(pts.map { P(it.x, it.y) }) else null
        }
        val grandes = contornos.sortedByDescending { Imgproc.contourArea(it) }.take(5)
        // Primero el contorno tal cual; si piezas que sobresalen del marco lo deforman, su envolvente convexa
        // con más tolerancia (las esquinas luego se afinan con las casillas, así que basta aproximado)
        val res = grandes.firstNotNullOfOrNull { cuadrilatero(it.toArray(), 0.02) }
            ?: grandes.firstNotNullOfOrNull { c ->
                val indices = MatOfInt()
                Imgproc.convexHull(c, indices)
                val todos = c.toArray()
                val envolvente = indices.toArray().map { todos[it] }.toTypedArray()
                indices.release()
                cuadrilatero(envolvente, 0.02) ?: cuadrilatero(envolvente, 0.04)
            }
        contornos.forEach { it.release() }
        return res
    }

    /** Dentro del contorno exterior, las 4 esquinas de las 64 casillas (sin el marco), en orden TL, TR, BR, BL. */
    private fun areaDeJuego(gris: Mat, exterior: List<P>): List<P> {
        val w = 640.0
        val h = Imgproc.getPerspectiveTransform(puntos(exterior), cuadrado(w))
        val plano = Mat()
        Imgproc.warpPerspective(gris, plano, h, Size(w, w))
        val perfilX = perfil(plano, dx = 1, dy = 0, eje = 0) // bordes verticales, sumados por columna
        val perfilY = perfil(plano, dx = 0, dy = 1, eje = 1) // bordes horizontales, sumados por fila
        plano.release()
        val maxMargen = (0.15 * w).toInt()
        val (izq, der) = Geometria.ajustarLineas(perfilX, maxMargen)
        val (arr, aba) = Geometria.ajustarLineas(perfilY, maxMargen)
        val n = perfilX.size - 1.0
        val inversa = h.inv()
        h.release()
        return proyectar(inversa, listOf(Point(izq.toDouble(), arr.toDouble()), Point(n - der, arr.toDouble()),
            Point(n - der, n - aba), Point(izq.toDouble(), n - aba))).also { inversa.release() }
    }

    private fun perfil(plano: Mat, dx: Int, dy: Int, eje: Int): DoubleArray {
        val g = Mat()
        Imgproc.Sobel(plano, g, CvType.CV_32F, dx, dy, 3)
        Core.absdiff(g, Scalar(0.0), g)
        val suma = Mat()
        Core.reduce(g, suma, eje, Core.REDUCE_SUM, CvType.CV_64F)
        val n = (suma.total()).toInt()
        val res = DoubleArray(n) { i -> if (eje == 0) suma.get(0, i)[0] else suma.get(i, 0)[0] }
        g.release(); suma.release()
        return res
    }

    /** Endereza el tablero a un cuadrado visto desde arriba a partir de sus esquinas a8, h8, h1, a1. */
    fun enderezar(foto: Bitmap, esquinas: List<P>): Mat {
        require(esquinas.size == 4)
        val gris = aGris(foto)
        return enderezarGris(gris, esquinas).also { gris.release() }
    }

    /**
     * Tablero enderezado a color para el dataset, con [margen] casillas alrededor para que entren las cabezas de las
     * piezas que se proyectan fuera del tablero (lejos de la cámara), a [px] píxeles por casilla y sin suavizar.
     * a8 queda a [margen] casillas del borde de arriba y del de la izquierda.
     */
    fun enderezarColor(foto: Bitmap, esquinas: List<P>, px: Int = 100, margen: Int = 2): Mat {
        require(esquinas.size == 4)
        val rgba = Mat()
        Utils.bitmapToMat(foto, rgba)
        val bgr = Mat()
        Imgproc.cvtColor(rgba, bgr, Imgproc.COLOR_RGBA2BGR) // imwrite espera BGR
        val m = (margen * px).toDouble()
        val l = 8.0 * px
        val destino = MatOfPoint2f(Point(m, m), Point(m + l, m), Point(m + l, m + l), Point(m, m + l))
        val h = Imgproc.getPerspectiveTransform(puntos(esquinas), destino)
        val plano = Mat()
        Imgproc.warpPerspective(bgr, plano, h, Size(l + 2 * m, l + 2 * m), Imgproc.INTER_CUBIC)
        Log.i("Ajedrez", "dataset color: cuadro ${foto.width}x${foto.height} -> ${plano.cols()}x${plano.rows()}")
        rgba.release(); bgr.release(); h.release(); destino.release()
        return plano
    }

    /**
     * Diferencia media de gris (0..255) por casilla entre dos tableros enderezados; índice 0 = a8.
     * Solo se mide la franja de la casilla donde apoya la base de la pieza (hacia la cámara).
     */
    fun cambios(antes: Mat, despues: Mat, lado: Geometria.Lado): DoubleArray {
        val dif = Mat()
        Core.absdiff(antes, despues, dif)
        val (x0, y0, x1, y1) = Geometria.zonaBase(lado).map { (it * CASILLA).toInt() }
        val res = DoubleArray(64) { i ->
            val zona = dif.submat(Rect((i % 8) * CASILLA + x0, (i / 8) * CASILLA + y0, x1 - x0, y1 - y0))
            Core.mean(zona).`val`[0].also { zona.release() }
        }
        dif.release()
        return res
    }

    /** Diferencia media de gris entre dos tableros enderezados (detecta movimiento entre cuadros). */
    fun diferenciaMedia(a: Mat, b: Mat): Double {
        val dif = Mat()
        Core.absdiff(a, b, dif)
        return Core.mean(dif).`val`[0].also { dif.release() }
    }

    /** Proyecta los puntos de la cuadrícula 9x9 del tablero enderezado a la imagen (para dibujarla). */
    fun cuadricula(esquinas: List<P>): List<P> {
        val h = Imgproc.getPerspectiveTransform(cuadrado(8.0), puntos(esquinas))
        return proyectar(h, List(81) { Point((it % 9).toDouble(), (it / 9).toDouble()) }).also { h.release() }
    }

    private fun aGris(foto: Bitmap): Mat {
        val rgba = Mat()
        Utils.bitmapToMat(foto, rgba)
        val gris = Mat()
        Imgproc.cvtColor(rgba, gris, Imgproc.COLOR_RGBA2GRAY)
        rgba.release()
        return gris
    }

    private fun enderezarGris(gris: Mat, esquinas: List<P>): Mat {
        val l = LADO.toDouble()
        val h = Imgproc.getPerspectiveTransform(puntos(esquinas), cuadrado(l))
        val plano = Mat()
        Imgproc.warpPerspective(gris, plano, h, Size(l, l))
        Imgproc.GaussianBlur(plano, plano, Size(5.0, 5.0), 0.0) // reduce ruido del sensor
        h.release()
        return plano
    }

    /** Gris medio y desviación de la parte central de cada casilla de un tablero enderezado. */
    private fun estadisticas(plano: Mat, liberar: Boolean = false): Pair<DoubleArray, DoubleArray> {
        val m = CASILLA / 5
        val medias = DoubleArray(64)
        val desv = DoubleArray(64)
        val media = MatOfDouble()
        val sd = MatOfDouble()
        for (i in 0 until 64) {
            val zona = plano.submat(Rect((i % 8) * CASILLA + m, (i / 8) * CASILLA + m, CASILLA - 2 * m, CASILLA - 2 * m))
            Core.meanStdDev(zona, media, sd)
            medias[i] = media.get(0, 0)[0]
            desv[i] = sd.get(0, 0)[0]
            zona.release()
        }
        media.release(); sd.release()
        if (liberar) plano.release()
        return medias to desv
    }

    private fun proyectar(h: Mat, ps: List<Point>): List<P> {
        val origen = MatOfPoint2f(*ps.toTypedArray())
        val destino = MatOfPoint2f()
        Core.perspectiveTransform(origen, destino, h)
        return destino.toArray().map { P(it.x, it.y) }.also { origen.release(); destino.release() }
    }

    private fun puntos(ps: List<P>) = MatOfPoint2f(*ps.map { Point(it.x, it.y) }.toTypedArray())

    private fun cuadrado(l: Double) = MatOfPoint2f(Point(0.0, 0.0), Point(l, 0.0), Point(l, l), Point(0.0, l))
}
