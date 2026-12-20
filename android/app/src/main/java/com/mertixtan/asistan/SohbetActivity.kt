package com.mertixtan.asistan

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class SohbetActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var depo: Depo
    private lateinit var liste: LinearLayout
    private lateinit var kaydirma: ScrollView
    private lateinit var kutu: EditText
    private var tts: TextToSpeech? = null
    private var ttsHazir = false
    private val gecmis = mutableListOf<Pair<String, String>>()
    private var calisiyor = false

    private val sistem = "Sen Mertixtan'sın; Mertixtan Studios'un yaptığı bir yapay zekâ asistansın. " +
        "Her zaman doğal, kısa ve nazik Türkçe cevap ver. Kendine asla Ultron ya da başka bir model adı verme. " +
        "Bu telefonda bilgisayarı kontrol edemezsin; bilmediğin bir şeyi uydurma."

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        depo = Depo(this)
        tts = TextToSpeech(this, this)

        val kok = dikey().apply { setBackgroundColor(Renk.ARKA) }
        kok.kenarBoslugu()

        val ust = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(12), dp(10), dp(8))
        }
        val baslik = dikey().apply {
            addView(metin("M · E · R · T · I · X · T · A · N", 17f, Renk.VURGU, true))
            addView(metin("Open Mertixtan · Mertixtan Studios", 11f, Renk.SOLUK))
        }
        ust.addView(baslik, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        ust.addView(dugme("Temizle") { gecmis.clear(); liste.removeAllViews(); karsila() })
        ust.addView(dugme("⚙ Ayarlar") { startActivity(Intent(this, AyarlarActivity::class.java)) }.apply {
            (layoutParams as? LinearLayout.LayoutParams)?.leftMargin = dp(8)
        })
        kok.addView(ust)

        liste = dikey().apply { setPadding(dp(14), dp(6), dp(14), dp(10)) }
        kaydirma = ScrollView(this).apply { addView(liste); isFillViewport = true }
        kok.addView(kaydirma, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        val alt = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(12))
        }
        kutu = girdi("Bir şey yaz…", "").apply {
            isSingleLine = false
            maxLines = 4
            imeOptions = EditorInfo.IME_ACTION_SEND
        }
        alt.addView(kutu, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        alt.addView(dugme("🎤") { konus() }.apply {
            (layoutParams as? LinearLayout.LayoutParams)?.leftMargin = dp(8)
        })
        alt.addView(dugme("Gönder", true) { gonder() }.apply {
            (layoutParams as? LinearLayout.LayoutParams)?.leftMargin = dp(8)
        })
        kok.addView(alt)
        setContentView(kok)
        karsila()
    }

    override fun onResume() {
        super.onResume()
        if (!depo.hazirMi()) {
            Toast.makeText(this, "Önce Ayarlar'dan bir model ve (gerekiyorsa) API anahtarı seç.", Toast.LENGTH_LONG).show()
            startActivity(Intent(this, AyarlarActivity::class.java))
        }
    }

    private fun karsila() {
        balon("Merhaba, ben Mertixtan. Sana nasıl yardımcı olabilirim? Yazabilir ya da 🎤 ile konuşabilirsin.", false)
    }

    private fun balon(t: String, kullanici: Boolean, hata: Boolean = false): TextView {
        val v = metin(t, 15.5f, if (hata) Renk.HATA else Renk.YAZI)
        v.setTextIsSelectable(true)
        v.setPadding(dp(14), dp(10), dp(14), dp(10))
        v.background = yuvarlak(if (kullanici) Renk.VURGU else Renk.PANEL, 16, if (kullanici) Renk.VURGU else android.graphics.Color.parseColor("#1c3358"))
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(8)
        lp.gravity = if (kullanici) Gravity.END else Gravity.START
        lp.marginStart = if (kullanici) dp(48) else 0
        lp.marginEnd = if (kullanici) 0 else dp(48)
        liste.addView(v, lp)
        asagi()
        return v
    }

    private fun asagi() = kaydirma.post { kaydirma.fullScroll(android.view.View.FOCUS_DOWN) }

    private fun gonder() {
        val t = kutu.text.toString().trim()
        if (t.isEmpty() || calisiyor) return
        if (!depo.hazirMi()) { startActivity(Intent(this, AyarlarActivity::class.java)); return }
        kutu.setText("")
        sor(t)
    }

    private fun sor(t: String) {
        calisiyor = true
        tts?.stop()
        balon(t, true)
        gecmis.add("user" to t)
        val cevap = balon("…", false)
        val gonderilecek = gecmis.takeLast(20).toList()
        Thread {
            try {
                var ilk = true
                val tam = Api.sohbet(depo, sistem, gonderilecek) { p ->
                    runOnUiThread {
                        cevap.text = if (ilk) p else cevap.text.toString() + p
                        ilk = false
                        asagi()
                    }
                }
                gecmis.add("assistant" to tam)
                runOnUiThread { sesliOku(tam) }
            } catch (e: Exception) {
                gecmis.removeLastOrNull() // cevap alinamayan soru, sonraki istege karismasin
                runOnUiThread {
                    cevap.text = e.message ?: "Bir sorun çıktı. Tekrar dener misin?"
                    cevap.setTextColor(Renk.HATA)
                }
            } finally {
                runOnUiThread { calisiyor = false }
            }
        }.start()
    }

    // -- Konusma tanima: sistemin kendi penceresi; uygulamaya mikrofon izni verilmez --------------------------

    private fun konus() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Dinliyorum…")
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(i, 7)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Bu telefonda konuşma tanıma yok. Yazarak dene.", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(kod: Int, sonuc: Int, veri: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(kod, sonuc, veri)
        if (kod != 7 || sonuc != RESULT_OK) return
        val t = veri?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim().orEmpty()
        if (t.isEmpty() || calisiyor) return
        if (!depo.hazirMi()) { startActivity(Intent(this, AyarlarActivity::class.java)); return }
        sor(t)
    }

    // -- Sesli okuma --------------------------------------------------------------------------------------

    override fun onInit(durum: Int) {
        if (durum != TextToSpeech.SUCCESS) return
        val sonuc = tts?.setLanguage(Locale("tr", "TR"))
        ttsHazir = sonuc != TextToSpeech.LANG_MISSING_DATA && sonuc != TextToSpeech.LANG_NOT_SUPPORTED
    }

    private fun sesliOku(t: String) {
        if (!depo.sesliOku) return
        if (!ttsHazir) return
        val temiz = t.replace(Regex("[*_`#>]"), "").replace(Regex("\\s+"), " ").take(1500)
        tts?.speak(temiz, TextToSpeech.QUEUE_FLUSH, null, "mx")
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
