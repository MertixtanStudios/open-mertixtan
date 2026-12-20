package com.mertixtan.asistan

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/** Saglayici: ad, adres, varsayilan model, anahtar gerekir mi. */
data class Saglayici(val ad: String, val adres: String, val model: String, val anahtar: Boolean, val bilgi: String)

val SAGLAYICILAR = listOf(
    Saglayici(
        "Gemini (Google)", "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-3.8-flash", true,
        "Ücretsiz anahtar: aistudio.google.com/apikey"
    ),
    Saglayici(
        "Groq", "https://api.groq.com/openai/v1", "", true,
        "Anahtar: console.groq.com/keys. 'Modelleri getir' ile model seç."
    ),
    Saglayici(
        "Kendi sunucum (OpenAI uyumlu)", "", "", false,
        "LM Studio, Ollama, llama.cpp ya da kendi sunucun. Adres örneği: http://192.168.1.20:1234/v1"
    ),
)

/** Api'nin ihtiyac duydugu ayarlar (testte telefon olmadan verilebilsin diye). */
interface Ayar {
    val adres: String
    val model: String
    val anahtar: String
}

/** Ayarlar yalnizca bu telefonda, uygulamanin ozel alaninda durur; hicbir yere gonderilmez. */
class Depo(ctx: Context) : Ayar {
    private val p = ctx.getSharedPreferences("mertixtan", Context.MODE_PRIVATE)

    var saglayici: Int
        get() = p.getInt("saglayici", 0).coerceIn(0, SAGLAYICILAR.size - 1)
        set(v) = p.edit().putInt("saglayici", v).apply()
    override var adres: String
        get() = p.getString("adres", null) ?: SAGLAYICILAR[saglayici].adres
        set(v) = p.edit().putString("adres", v.trim().trimEnd('/')).apply()
    override var model: String
        get() = p.getString("model", null) ?: SAGLAYICILAR[saglayici].model
        set(v) = p.edit().putString("model", v.trim()).apply()
    override var anahtar: String
        get() = p.getString("anahtar", "") ?: ""
        set(v) = p.edit().putString("anahtar", v.trim()).apply()
    var sesliOku: Boolean
        get() = p.getBoolean("sesliOku", true)
        set(v) = p.edit().putBoolean("sesliOku", v).apply()

    /** Pilot erisim seviyesi (Windows'takiyle ayni): 0 Kapali, 1 Yalnizca izle, 2 Her adimda sor, 3 Tam. */
    var seviye: Int
        get() = p.getInt("seviye", PilotSeviye.SOR).coerceIn(0, 3)
        set(v) = p.edit().putInt("seviye", v.coerceIn(0, 3)).apply()
    /** Ekran icerigi secilen modele gonderilir: bunu kullanici bilerek kabul etmeden Pilot calismaz. */
    var pilotOnay: Boolean
        get() = p.getBoolean("pilotOnay", false)
        set(v) = p.edit().putBoolean("pilotOnay", v).apply()
    /** Sohbet ekraninda Pilot acik mi: acikken yazdigin / soyledigin istek Pilot'a gider. */
    var pilotAcik: Boolean
        get() = p.getBoolean("pilotAcik", false)
        set(v) = p.edit().putBoolean("pilotAcik", v).apply()

    fun hazirMi(): Boolean = adres.isNotBlank() && model.isNotBlank() &&
        (!SAGLAYICILAR[saglayici].anahtar || anahtar.isNotBlank())
}

class ApiHatasi(mesaj: String) : Exception(mesaj)

/** Ozel agdaki (LAN) adresler disinda sifrelenmemis http'ye anahtar gonderilmez. */
fun ozelAdresMi(host: String): Boolean {
    val h = host.lowercase()
    if (h == "localhost" || h.endsWith(".local") || h == "::1") return true
    val p = h.split('.').mapNotNull { it.toIntOrNull() }
    if (p.size != 4) return false
    return p[0] == 10 || p[0] == 127 || (p[0] == 192 && p[1] == 168) || (p[0] == 172 && p[1] in 16..31)
}

object Api {
    private fun ac(depo: Ayar, yol: String, govde: String?): HttpURLConnection {
        val url = URL(depo.adres + yol)
        if (url.protocol == "http" && !ozelAdresMi(url.host)) {
            throw ApiHatasi("Şifresiz http yalnızca ev ağındaki adreslerde kullanılır. https:// adresi gir.")
        }
        val c = url.openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 180000 // bilgisayardaki yerel modeller ilk cevaba uzun sürebilir
        c.setRequestProperty("Accept", "application/json")
        if (depo.anahtar.isNotBlank()) c.setRequestProperty("Authorization", "Bearer " + depo.anahtar)
        if (govde != null) {
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            c.outputStream.use { it.write(govde.toByteArray(Charsets.UTF_8)) }
        }
        return c
    }

    /** Hata kodunu Turkce, anlasilir bir cumleye cevirir. */
    fun hataMetni(kod: Int, govde: String): String = when (kod) {
        401, 403 -> "API anahtarı kabul edilmedi. Ayarlardan anahtarı kontrol et."
        404 -> "Model ya da adres bulunamadı. Ayarlardan 'Modelleri getir' ile başka bir model seç."
        429 -> "Sağlayıcının istek sınırına takıldım. Biraz bekleyip tekrar dene."
        400 -> "Model bu isteği kabul etmedi. Başka bir model seçip tekrar dene."
        in 500..599 -> "Model sunucusu şu an hata veriyor. Biraz sonra tekrar dene."
        else -> "Bir sorun çıktı ($kod). " + govde.take(120)
    }

    private fun kontrol(c: HttpURLConnection) {
        val kod = c.responseCode
        if (kod in 200..299) return
        val g = try { c.errorStream?.bufferedReader()?.readText() ?: "" } catch (_: Exception) { "" }
        throw ApiHatasi(hataMetni(kod, g))
    }

    private fun agHatasi(e: Exception): ApiHatasi = when (e) {
        is ApiHatasi -> e
        is java.net.SocketTimeoutException -> ApiHatasi("Model zamanında cevap vermedi. Tekrar dene.")
        is java.net.UnknownHostException, is java.net.ConnectException ->
            ApiHatasi("Model sunucusuna bağlanamadım. İnternet bağlantını ve adresi kontrol et.")
        is javax.net.ssl.SSLException -> ApiHatasi("Güvenli bağlantı kurulamadı. Adresi ve saat ayarını kontrol et.")
        is java.net.MalformedURLException, is IllegalArgumentException -> ApiHatasi("Adres geçersiz. Ayarlardan düzelt.")
        else -> ApiHatasi("Bir sorun çıktı: " + (e.message ?: e.javaClass.simpleName))
    }

    fun modeller(depo: Ayar): List<String> {
        try {
            val c = ac(depo, "/models", null)
            kontrol(c)
            val j = JSONObject(c.inputStream.bufferedReader().readText())
            val a = j.optJSONArray("data") ?: JSONArray()
            return (0 until a.length()).map { a.getJSONObject(it).optString("id").removePrefix("models/") }
                .filter { it.isNotBlank() }.sorted()
        } catch (e: Exception) {
            throw agHatasi(e)
        }
    }

    /** Tum sistem notlari tek mesajda ve basta: Qwen tabanli yerel modeller baska turlusunu reddeder. */
    fun govde(
        depo: Ayar, sistem: String, gecmis: List<Pair<String, String>>, akis: Boolean,
        sicaklik: Double = 0.6, enFazla: Int = 900
    ): String {
        val m = JSONArray()
        m.put(JSONObject().put("role", "system").put("content", sistem))
        gecmis.forEach { (rol, metin) -> m.put(JSONObject().put("role", rol).put("content", metin)) }
        return JSONObject().put("model", depo.model).put("messages", m).put("stream", akis)
            .put("temperature", sicaklik).put("max_tokens", enFazla).toString()
    }

    /** Cevabi parca parca verir (akis); tamamlaninca tum metni dondurur. */
    fun sohbet(
        depo: Ayar, sistem: String, gecmis: List<Pair<String, String>>,
        sicaklik: Double = 0.6, enFazla: Int = 900, parca: (String) -> Unit
    ): String {
        try {
            val c = ac(depo, "/chat/completions", govde(depo, sistem, gecmis, true, sicaklik, enFazla))
            kontrol(c)
            val tam = StringBuilder()
            BufferedReader(InputStreamReader(c.inputStream, Charsets.UTF_8)).use { r ->
                while (true) {
                    val satir = r.readLine() ?: break
                    if (!satir.startsWith("data:")) continue
                    val d = satir.substring(5).trim()
                    if (d == "[DONE]") break
                    val ch = try { JSONObject(d) } catch (_: Exception) { continue }
                    val delta = ch.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("delta") ?: continue
                    val metin = delta.optString("content", "")
                    if (metin.isNotEmpty() && metin != "null") { tam.append(metin); parca(metin) }
                }
            }
            if (tam.isBlank()) throw ApiHatasi("Model boş cevap verdi. Tekrar dene ya da başka bir model seç.")
            return tam.toString()
        } catch (e: Exception) {
            throw agHatasi(e)
        }
    }

    fun dene(depo: Ayar): String = sohbet(
        depo, "Kısa ve Türkçe cevap ver.", listOf("user" to "Tek kelimeyle: merhaba")
    ) { }.trim()
}
