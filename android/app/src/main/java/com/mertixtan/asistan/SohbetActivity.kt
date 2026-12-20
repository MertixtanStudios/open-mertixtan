package com.mertixtan.asistan

import android.app.Activity
import android.content.ActivityNotFoundException
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Button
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
    private lateinit var pilotDugme: Button
    private lateinit var mikDugme: Button
    private var taniyici: SpeechRecognizer? = null
    private var dinliyor = false

    private val sistem = "Sen Mertixtan'sın; Mertixtan Studios'un yaptığı bir yapay zekâ asistansın. " +
        "Her zaman doğal, kısa ve nazik Türkçe cevap ver. Kendine asla Ultron ya da başka bir model adı verme. " +
        "Telefonu yalnızca Pilot açıkken ve kullanıcı izin verdiyse kontrol edebilirsin; şu an sohbet ediyorsun. Bilmediğin bir şeyi uydurma."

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
        pilotDugme = dugme("") { pilotDegistir() }
        ust.addView(pilotDugme)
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
        mikDugme = dugme("🎤") { konus() }.apply {
            (layoutParams as? LinearLayout.LayoutParams)?.leftMargin = dp(8)
        }
        alt.addView(mikDugme)
        alt.addView(dugme("Gönder", true) { gonder() }.apply {
            (layoutParams as? LinearLayout.LayoutParams)?.leftMargin = dp(8)
        })
        kok.addView(alt)
        setContentView(kok)
        pilotYaz()
        karsila()
    }

    private fun pilotYaz() {
        pilotDugme.text = if (depo.pilotAcik) "● Pilot" else "○ Pilot"
        pilotDugme.setTextColor(if (depo.pilotAcik) Renk.VURGU else Renk.SOLUK)
    }

    /** Pilot'u acar/kapatir. Acmadan once izinler ve onay eksikse Ayarlar'a goturur. */
    private fun pilotDegistir() {
        if (depo.pilotAcik) {
            depo.pilotAcik = false
            PilotHizmeti.durdur()
            pilotYaz()
            balon("Pilot kapandı. Artık yalnızca sohbet ediyorum.", false)
            return
        }
        val eksik = when {
            !PilotHizmeti.acikMi(this) -> "Pilot için Erişilebilirlik izni gerekli."
            !depo.pilotOnay -> "Pilot'u kullanmak için onay vermelisin."
            depo.seviye <= PilotSeviye.IZLE -> "Telefon erişimi '${PilotSeviye.adlar[depo.seviye]}'."
            else -> null
        }
        if (eksik != null) {
            Toast.makeText(this, "$eksik Ayarlar > Pilot bölümünden düzelt.", Toast.LENGTH_LONG).show()
            startActivity(Intent(this, AyarlarActivity::class.java))
            return
        }
        depo.pilotAcik = true
        pilotYaz()
        balon("Pilot açık. Telefonda ne yapmamı istediğini yaz ya da 🎤 ile söyle. Çalışırken ekranın üstündeki “Durdur” düğmesiyle beni durdurabilirsin.", false)
    }

    override fun onPause() {
        PilotKutu.dinleyici = null
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        pilotYaz()
        PilotKutu.dinleyici = { t -> balon(t, false) }
        PilotKutu.bosalt()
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
        if (depo.pilotAcik) { pilotIstegi(t); return }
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

    /** Pilot acikken istek Pilot'a gider; cevaplar PilotKutu uzerinden bu ekrana duser. */
    private fun pilotIstegi(t: String) {
        balon(t, true)
        val hata = PilotHizmeti.baslat(this, t)
        if (hata != null) { balon(hata, false, true); return }
        balon("Pilot çalışıyor…", false)
        // uygulama arka plana gecer: Pilot'un ilk komutu (genelde bir uygulama acmak) onde calissin
        kutu.postDelayed({ if (PilotHizmeti.calisiyorMu()) moveTaskToBack(true) }, 700)
    }

    // -- Konusma tanima: mikrofon izni yalnizca sen 🎤'a basinca, aciklamasiyla istenir --------------------------

    private fun konus() {
        if (dinliyor) { taniyici?.stopListening(); return }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            android.app.AlertDialog.Builder(this)
                .setTitle("Mikrofon izni")
                .setMessage("Konuşmanı yazıya çevirmek için mikrofona ihtiyaç var. Mikrofon yalnızca 🎤'a bastığın sürece dinler; ses kaydedilmez ve saklanmaz. Android'in konuşma tanıma servisi çözer.")
                .setPositiveButton("İzin ver") { _, _ -> requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 8) }
                .setNegativeButton("Vazgeç", null).show()
            return
        }
        dinle()
    }

    override fun onRequestPermissionsResult(kod: Int, izinler: Array<out String>, sonuc: IntArray) {
        super.onRequestPermissionsResult(kod, izinler, sonuc)
        if (kod == 8) {
            if (sonuc.firstOrNull() == PackageManager.PERMISSION_GRANTED) dinle()
            else Toast.makeText(this, "Mikrofon izni verilmedi. Yazarak devam edebilirsin.", Toast.LENGTH_LONG).show()
        }
    }

    private fun dinle() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { sistemPenceresi(); return }
        taniyici?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(this)
        taniyici = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) { dinliyor = true; mikDugme.text = "⏹"; kutu.hint = "Dinliyorum…" }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(t: Int, p: Bundle?) {}
            override fun onPartialResults(p: Bundle?) {
                p?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { kutu.setText(it) }
            }
            override fun onError(h: Int) {
                bitti()
                val m = when (h) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Seni duyamadım. Tekrar dener misin?"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mikrofon izni yok."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Konuşma tanıma için internet gerekiyor olabilir."
                    SpeechRecognizer.ERROR_CLIENT -> return
                    else -> "Konuşma tanıma çalışmadı (kod $h)."
                }
                Toast.makeText(this@SohbetActivity, m, Toast.LENGTH_SHORT).show()
            }
            override fun onResults(p: Bundle?) {
                bitti()
                val t = p?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                if (t.isEmpty() || calisiyor) return
                kutu.setText("")
                if (!depo.hazirMi()) { startActivity(Intent(this@SohbetActivity, AyarlarActivity::class.java)); return }
                sor(t)
            }
            private fun bitti() { dinliyor = false; mikDugme.text = "🎤"; kutu.hint = "Bir şey yaz…" }
        })
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        })
    }

    /** Konusma tanima servisi yoksa sistemin kendi penceresi. */
    private fun sistemPenceresi() {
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
        taniyici?.destroy()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
