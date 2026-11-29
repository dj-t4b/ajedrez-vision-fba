package bo.utb.ajedrez.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Jugadas leídas mientras no había conexión con el servidor. Se guardan en el celular (sobreviven a
 * cerrar la app) y se envían en orden cuando vuelve la conexión.
 */
class ColaJugadas(contexto: Context) {

    /** @param fenAntes posición antes de la jugada, para poder deshacerla sin conexión */
    data class Pendiente(val partida: Long, val uci: String, val confianza: Double, val san: String, val fenAntes: String)

    private val prefs = contexto.getSharedPreferences("cola", Context.MODE_PRIVATE)
    private var lista: MutableList<Pendiente> = leer()

    val vacia get() = lista.isEmpty()
    val tamano get() = lista.size

    fun primera() = lista.first()
    fun agregar(j: Pendiente) { lista += j; escribir() }
    fun quitarPrimera() { lista.removeAt(0); escribir() }
    fun quitarUltima(): Pendiente? = lista.removeLastOrNull()?.also { escribir() }
    fun limpiar() { lista.clear(); escribir() }

    private fun leer(): MutableList<Pendiente> {
        val a = JSONArray(prefs.getString("jugadas", "[]"))
        return MutableList(a.length()) { i ->
            val o = a.getJSONObject(i)
            Pendiente(o.getLong("partida"), o.getString("uci"), o.getDouble("confianza"), o.getString("san"), o.getString("fenAntes"))
        }
    }

    private fun escribir() {
        val a = JSONArray(lista.map {
            JSONObject().put("partida", it.partida).put("uci", it.uci).put("confianza", it.confianza)
                .put("san", it.san).put("fenAntes", it.fenAntes)
        })
        prefs.edit().putString("jugadas", a.toString()).apply()
    }
}
