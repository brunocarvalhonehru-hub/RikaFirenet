package fr.perso.rika

import org.json.JSONObject
import java.net.CookieHandler
import java.net.CookieManager
import java.net.CookiePolicy
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class RikaException(msg: String) : Exception(msg)

/** État du poêle : « controls » (réglages modifiables) et « sensors » (mesures). */
class StoveState(val raw: JSONObject) {
    val controls: JSONObject get() = raw.optJSONObject("controls") ?: JSONObject()
    val sensors: JSONObject get() = raw.optJSONObject("sensors") ?: JSONObject()
    fun num(o: JSONObject, k: String): Double? {
        if (!o.has(k) || o.isNull(k)) return null
        return o.optString(k).replace(',', '.').toDoubleOrNull()
    }
    val on: Boolean get() = controls.optBoolean("onOff", false)
    val mode: Int get() = controls.optInt("operatingMode", 0)
    val targetTemp: Double? get() = num(controls, "targetTemperature")
    val power: Int? get() = num(controls, "heatingPower")?.toInt()
    val roomTemp: Double? get() = num(sensors, "inputRoomTemperature")
    val flameTemp: Double? get() = num(sensors, "inputFlameTemperature")
    val mainState: Int get() = sensors.optInt("statusMainState", -1)
    val subState: Int get() = sensors.optInt("statusSubState", -1)
    val error: Int get() = sensors.optInt("statusError", 0)

    /** Libellés d'après les valeurs connues de statusMainState / statusSubState. */
    fun phase(): String = when (mainState) {
        1 -> if (subState == 1) "En veille" else "Éteint"
        2 -> "Allumage"
        3 -> "Démarrage"
        4 -> "En fonctionnement"
        5 -> "Nettoyage"
        6 -> "Extinction (fin de combustion)"
        -1 -> "—"
        else -> "État $mainState"
    }
}

/** Client de l'API non officielle Rika Firenet (le même site web que l'appli officielle). */
object RikaApi {
    private const val BASE = "https://www.rika-firenet.com"

    init {
        if (CookieHandler.getDefault() == null) CookieHandler.setDefault(CookieManager(null, CookiePolicy.ACCEPT_ALL))
    }

    private class Resp(val code: Int, val body: String, val finalUrl: String)

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun call(method: String, path: String, form: String? = null): Resp {
        val c = URL(BASE + path).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 15000
        c.readTimeout = 20000
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) PoeleRika")
        if (form != null) {
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            c.outputStream.use { it.write(form.toByteArray()) }
        }
        val code = c.responseCode
        val stream = if (code >= 400) c.errorStream else c.inputStream
        val body = stream?.bufferedReader()?.use { it.readText() } ?: ""
        return Resp(code, body, c.url.toString())
    }

    fun login(email: String, password: String) {
        val r = call("POST", "/web/login", "email=${enc(email)}&password=${enc(password)}")
        if (r.code >= 400) throw RikaException("Connexion refusée (HTTP ${r.code})")
        if (r.finalUrl.contains("/login")) throw RikaException("Identifiants refusés par Rika Firenet")
    }

    private fun parse(body: String): JSONObject? =
        try { JSONObject(body) } catch (_: Exception) { null }

    fun status(ctx: android.content.Context): StoveState {
        val id = Store.stoveId(ctx)
        fun get() = call("GET", "/api/client/$id/status?nocache=${System.currentTimeMillis()}")
        var r = get()
        var j = if (r.code == 200) parse(r.body) else null
        if (j == null) { // session expirée : nouvelle connexion puis un second essai
            login(Store.email(ctx), Store.password(ctx))
            r = get()
            j = if (r.code == 200) parse(r.body) else null
        }
        if (j == null) throw RikaException("Réponse inattendue du poêle (HTTP ${r.code}). Vérifiez le numéro du poêle.")
        return StoveState(j)
    }

    /** Envoie les modifications : Firenet attend TOUT l'objet « controls » avec sa révision. */
    fun setControls(ctx: android.content.Context, changes: Map<String, Any>) {
        val id = Store.stoveId(ctx)
        for (attempt in 1..2) {
            val st = status(ctx)
            val controls = st.controls
            for ((k, v) in changes) controls.put(k, v)
            val keys = controls.keys().asSequence().toList()
            val form = keys.joinToString("&") { k ->
                val v = controls.get(k)
                val s = when (v) { is Boolean -> if (v) "true" else "false"; else -> v.toString() }
                "${enc(k)}=${enc(s)}"
            }
            val r = call("POST", "/api/client/$id/controls", form)
            if (r.code in 200..299) return
            if (r.code == 404 && r.body.contains("outdated", true) && attempt == 1) continue
            throw RikaException("Commande refusée (HTTP ${r.code}) ${r.body.take(120)}")
        }
    }
}
