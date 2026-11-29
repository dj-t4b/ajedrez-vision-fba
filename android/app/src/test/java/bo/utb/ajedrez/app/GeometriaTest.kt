package bo.utb.ajedrez.app

import bo.utb.ajedrez.app.Geometria.Lado
import bo.utb.ajedrez.app.Geometria.P
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeometriaTest {

    // Cámara inclinada desde el lado de las blancas: el borde de abajo (fila 1) se ve más ancho.
    private val trapecio = listOf(P(300.0, 200.0), P(700.0, 200.0), P(900.0, 800.0), P(100.0, 800.0))

    @Test fun ladoCercanoEsElBordeMasLargo() {
        assertEquals(Lado.ABAJO, Geometria.ladoCercano(trapecio))
        val desdeLaDerecha = listOf(P(100.0, 100.0), P(800.0, 0.0), P(800.0, 1000.0), P(100.0, 900.0))
        assertEquals(Lado.DERECHA, Geometria.ladoCercano(desdeLaDerecha))
    }

    @Test fun zonaBaseQuedaHaciaLaCamara() {
        val z = Geometria.zonaBase(Lado.ABAJO)
        assertTrue((z[1] + z[3]) / 2 > 0.5) // centrada un poco hacia abajo (la cámara)
        assertTrue(z[1] > 0.25 && z[3] < 0.95) // sin tocar los bordes, que tapan las piezas vecinas
    }

    /**
     * Grises medios de la posición inicial vista con a8 arriba a la izquierda: casillas claras 200,
     * oscuras 90; las piezas blancas suben el gris de su casilla y las negras lo bajan.
     */
    private fun inicialNormal() = DoubleArray(64) { i ->
        val f = i / 8
        val c = i % 8
        val base = if ((f + c) % 2 == 0) 200.0 else 90.0
        when (f) {
            0, 1 -> base * 0.5 + 20   // negras
            6, 7 -> base * 0.5 + 120  // blancas
            else -> base
        }
    }

    /** Gira el candidato 180° (cámara del lado de las negras). */
    private fun girar(m: DoubleArray) = DoubleArray(64) { m[63 - it] }

    /** Refleja izquierda-derecha (el detector puede entregar la cuadrícula espejada). */
    private fun espejar(m: DoubleArray) = DoubleArray(64) { m[(it / 8) * 8 + 7 - it % 8] }

    @Test fun orientacionNormal() {
        assertArrayEquals(intArrayOf(0, 1, 2, 3), Geometria.orientar(inicialNormal()))
    }

    @Test fun orientacionGirada() {
        // a8 queda abajo-der (2), h8 abajo-izq (3), h1 arriba-izq (0), a1 arriba-der (1)
        assertArrayEquals(intArrayOf(2, 3, 0, 1), Geometria.orientar(girar(inicialNormal())))
    }

    @Test fun orientacionEspejada() {
        assertArrayEquals(intArrayOf(1, 0, 3, 2), Geometria.orientar(espejar(inicialNormal())))
    }

    @Test fun ajustarLineasEncuentraElMarco() {
        // Tablero enderezado de 641 px con marco de 40 px a la izquierda y 25 a la derecha
        val perfil = DoubleArray(641) { 1.0 }
        val paso = (640 - 40 - 25) / 8.0
        for (k in 0..8) perfil[Math.round(40 + k * paso).toInt()] = 50.0
        perfil[0] = 80.0; perfil[640] = 80.0 // el borde exterior también es fuerte
        perfil[300] = 60.0 // borde suelto de una pieza
        assertEquals(40 to 25, Geometria.ajustarLineas(perfil, 96))
    }

    @Test fun ajustarLineasConPerspectivaYFranjaDeLetras() {
        // Bordes medidos en el tablero grande (franja clara con letras en el marco): las casillas se
        // achican de 100 a 49 px por la perspectiva que dejó el contorno exterior
        val perfil = DoubleArray(640) { 1.0 }
        for (e in intArrayOf(51, 151, 239, 319, 390, 455, 513, 567, 616)) perfil[e] = 50.0
        perfil[2] = 80.0; perfil[39] = 30.0; perfil[637] = 80.0 // borde exterior y línea de la franja
        val (a, b) = Geometria.ajustarLineas(perfil, 96)
        assertTrue("márgenes $a, $b", Math.abs(a - 51) <= 2 && Math.abs(639 - b - 616) <= 2)
    }

    @Test fun lineasRealesSoloExigenLasDelCentro() {
        // Las líneas 2..6 están corridas unos px; la 0 y la 8 caen donde sea (franja del marco, piezas)
        val perfil = DoubleArray(540) { 1.0 }
        val bordes = intArrayOf(12, 86, 160, 218, 275, 331, 388, 450, 538)
        for (e in bordes) perfil[e] = 50.0
        val res = Geometria.lineasReales(perfil, 30, 60, Geometria.FILAS_CENTRO)!!
        for (k in Geometria.FILAS_CENTRO) assertEquals((bordes[k] - 30) / 60.0, res[k], 1e-9)
    }

    @Test fun lineasRealesSinCuadriculaDevuelveNull() {
        val perfil = DoubleArray(540) { if (it in 100..110) 50.0 else 1.0 } // un solo borde: pasos imposibles
        assertEquals(null, Geometria.lineasReales(perfil, 30, 60, 1..7))
    }

    @Test fun crucesCentroConLineaInclinada() {
        // La columna 7 pasa por x=7,05 en y=3 y por 6,97 en y=5; las filas son parejas
        val pareja = DoubleArray(9) { it.toDouble() }
        val c3 = pareja.copyOf().also { it[7] = 7.05 }
        val c5 = pareja.copyOf().also { it[7] = 6.97 }
        val cruces = Geometria.crucesCentro(c3, c5, pareja, pareja)
        assertEquals(35, cruces.size)
        val (medido, ideal) = cruces.first { it.second == Geometria.P(7.0, 6.0) }
        assertEquals(7.05 + (6.97 - 7.05) * (6 - 3) / 2.0, medido.x, 1e-9)
        assertEquals(6.0, medido.y, 1e-9)
        assertEquals(Geometria.P(4.0, 4.0), cruces.first { it.second == Geometria.P(4.0, 4.0) }.first)
    }

    @Test fun ordenarEsquinas() {
        val desordenadas = listOf(trapecio[2], trapecio[0], trapecio[3], trapecio[1])
        assertEquals(trapecio, Geometria.ordenar(desordenadas))
    }

    @Test fun puntajeInicialPrefiereElCentroVacio() {
        val desv = DoubleArray(64) { i -> if (i / 8 in 2..5) 3.0 else 25.0 }
        val corrida = DoubleArray(64) { i -> if (i / 8 in 3..6) 3.0 else 25.0 } // candidato desplazado una fila
        assertTrue(Geometria.puntajeInicial(desv) > Geometria.puntajeInicial(corrida))
    }
}
