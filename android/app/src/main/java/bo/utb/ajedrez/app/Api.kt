package bo.utb.ajedrez.app

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** @param sinConexion no respondió ninguna dirección (ni internet ni la red local) */
class ErrorApi(mensaje: String, val desvinculado: Boolean = false, val sinConexion: Boolean = false) : Exception(mensaje)

/**
 * Cliente del celular de una mesa. No hay cuenta de usuario: el celular se vincula a un torneo con el
 * QR o el PIN que muestra la web y desde ahí usa su propio token. Llamar fuera del hilo principal.
 *
 * Usa primero la dirección de internet (túnel) y, si no responde, la de la red local como respaldo.
 */
class Api(contexto: Context) {

    private val prefs = contexto.getSharedPreferences("dispositivo", Context.MODE_PRIVATE)

    /** Dirección en la red local (respaldo). */
    var servidor: String
        get() = prefs.getString("servidor", "http://localhost:8080/ajedrez")!!
        set(v) = prefs.edit().putString("servidor", v.trim().trimEnd('/')).apply()

    /** Dirección por internet (principal), si el QR la trae. */
    var internet: String?
        get() = prefs.getString("internet", null)
        set(v) = prefs.edit().putString("internet", v?.trim()?.trimEnd('/')?.ifBlank { null }).apply()

    var token: String?
        get() = prefs.getString("token", null)
        set(v) = prefs.edit().putString("token", v).apply()

    /** Canjea el PIN por un token de este celular. */
    fun vincular(pin: String): JSONObject {
        val r = JSONObject(pedir("POST", "/api/v1/dispositivo/vincular", JSONObject().put("pin", pin.trim())))
        token = r.getString("token")
        return r
    }

    /** Código, mesa y la partida en curso de la mesa (o null). Informa de paso qué hace la cámara. */
    fun estado(deteccion: String) = JSONObject(pedir("GET", "/api/v1/dispositivo/estado?deteccion=$deteccion"))

    fun registrarJugada(uci: String, confianza: Double) =
        JSONObject(pedir("POST", "/api/v1/dispositivo/jugadas", JSONObject().put("uci", uci).put("confianza", confianza)))

    /** El celular deja el torneo; el servidor lo rechaza si la mesa tiene una partida iniciada en curso. */
    fun desvincularse() {
        pedir("DELETE", "/api/v1/dispositivo")
        token = null
    }

    fun deshacer() = JSONObject(pedir("DELETE", "/api/v1/dispositivo/jugadas/ultima"))

    fun terminar(resultado: String) =
        JSONObject(pedir("POST", "/api/v1/dispositivo/resultado", JSONObject().put("resultado", resultado)))

    /** Prueba internet y después la red local; un error del servidor (4xx/5xx) no se reintenta en la otra. */
    private fun pedir(metodo: String, ruta: String, cuerpo: JSONObject? = null): String {
        val direcciones = listOfNotNull(internet, servidor).distinct()
        for (base in direcciones) {
            try {
                return pedirEn(base, metodo, ruta, cuerpo)
            } catch (e: IOException) {
                continue // sin respuesta en esta dirección: probar la siguiente
            }
        }
        throw ErrorApi("Sin conexión con el servidor (${direcciones.joinToString(" ni ")}).", sinConexion = true)
    }

    private fun pedirEn(base: String, metodo: String, ruta: String, cuerpo: JSONObject?): String {
        val con = try {
            URL(base + ruta).openConnection() as HttpURLConnection
        } catch (e: Exception) {
            throw ErrorApi("Dirección del servidor inválida: $base")
        }
        try {
            con.requestMethod = metodo
            con.connectTimeout = 4000
            con.readTimeout = 10000
            token?.let { con.setRequestProperty("X-Dispositivo", it) }
            if (cuerpo != null) {
                con.doOutput = true
                con.setRequestProperty("Content-Type", "application/json")
                con.outputStream.use { it.write(cuerpo.toString().toByteArray()) }
            }
            val codigo = con.responseCode
            val texto = (if (codigo < 400) con.inputStream else con.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            if (codigo >= 400) {
                val detalle = runCatching { JSONObject(texto).optString("detail") }.getOrNull()
                val desvinculado = codigo == 401 && ruta != "/api/v1/dispositivo/vincular"
                if (desvinculado) token = null
                throw ErrorApi(if (detalle.isNullOrBlank()) "Error $codigo del servidor" else detalle, desvinculado)
            }
            return texto
        } finally {
            con.disconnect()
        }
    }

    /** Lo que trae el QR de la web. */
    data class Qr(val internet: String?, val local: String, val pin: String)

    companion object {
        /** ajedrezfba://vincular?i=<internet>&s=<red local>&p=<pin> (i es opcional). */
        fun leerQr(texto: String): Qr? {
            if (!texto.startsWith("ajedrezfba://vincular")) return null
            val uri = Uri.parse(texto)
            val s = uri.getQueryParameter("s") ?: return null
            val p = uri.getQueryParameter("p") ?: return null
            return Qr(uri.getQueryParameter("i"), s, p)
        }
    }
}
