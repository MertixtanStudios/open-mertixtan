package com.mertixtan.asistan

import android.app.Activity
import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView

class AyarlarActivity : Activity() {
    private lateinit var depo: Depo
    private lateinit var secici: Spinner
    private lateinit var bilgi: TextView
    private lateinit var adres: EditText
    private lateinit var model: EditText
    private lateinit var anahtar: EditText
    private lateinit var durum: TextView
    private var yukleniyor = true
    private lateinit var pilotDurum: TextView
    private lateinit var mikDurum: TextView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        depo = Depo(this)

        val kok = dikey().apply { setBackgroundColor(Renk.ARKA) }
        kok.kenarBoslugu()
        val ic = dikey().apply { setPadding(dp(18), dp(14), dp(18), dp(24)) }

        ic.addView(metin("Ayarlar", 22f, Renk.VURGU, true))
        ic.addView(metin("Bilgiler yalnızca bu telefonda durur; seçtiğin model sağlayıcısı dışında kimseye gönderilmez.", 12f, Renk.SOLUK).apply { setPadding(0, dp(4), 0, dp(14)) })

        ic.addView(etiket("Model sağlayıcısı"))
        secici = Spinner(this)
        secici.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, SAGLAYICILAR.map { it.ad })
        secici.setSelection(depo.saglayici)
        ic.addView(secici)
        bilgi = metin("", 12f, Renk.SOLUK).apply { setPadding(0, dp(4), 0, dp(8)) }
        ic.addView(bilgi)

        ic.addView(etiket("Sunucu adresi"))
        adres = girdi("https://…/v1", depo.adres)
        ic.addView(adres)

        ic.addView(etiket("API anahtarı"))
        anahtar = girdi("Anahtarını buraya yapıştır", depo.anahtar, true)
        ic.addView(anahtar)

        ic.addView(etiket("Model"))
        model = girdi("model adı", depo.model)
        ic.addView(model)
        ic.addView(dugme("Modelleri getir") { modelleriGetir() }.apply {
            (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(8)
        })

        val oku = CheckBox(this).apply {
            text = "Cevapları sesli oku"
            setTextColor(Renk.YAZI)
            isChecked = depo.sesliOku
            setOnCheckedChangeListener { _, v -> depo.sesliOku = v }
            setPadding(0, dp(12), 0, dp(4))
        }
        ic.addView(oku)

        // ---- Pilot: telefonu senin adina kullanir (Windows'taki Pilot'un birebir karsiligi) ----
        ic.addView(metin("Pilot", 18f, Renk.VURGU, true).apply { setPadding(0, dp(22), 0, dp(2)) })
        ic.addView(metin(
            "Pilot, sen istediğinde ekrandaki yazıları okur ve senin adına uygulama açar, dokunur, yazar, kaydırır. " +
                "Windows'taki Pilot ile aynı komutları kullanır. Ekran yazıları, seçtiğin model sağlayıcısına gönderilir. " +
                "Parola alanlarının içeriğini okumaz ve parola yazmaz. Silme, gönderme, ödeme gibi adımlarda ve Ayarlar / izin ekranlarında " +
                "(Tam erişimde bile) her seferinde sana sorar. Ekranın üstündeki “Durdur” ile istediğin an durdurursun.",
            12f, Renk.SOLUK
        ).apply { setPadding(0, 0, 0, dp(8)) })

        ic.addView(etiket("1) Erişilebilirlik izni (Pilot'un ekranı görmesi için)"))
        pilotDurum = metin("", 13f, Renk.YAZI)
        ic.addView(pilotDurum)
        ic.addView(dugme("Erişilebilirlik ayarlarını aç") {
            try { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } catch (_: Exception) {}
        }.apply { (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(6) })
        ic.addView(metin(
            "Orada “Mertixtan Pilot”u bul ve aç. Android 13 ve üstünde, APK'yı dışarıdan kurduysan anahtar gri olabilir: " +
                "aşağıdaki “Uygulama bilgisi”ne gir, sağ üstteki ⋮ menüsünden “Kısıtlı ayarlara izin ver”i seç, sonra tekrar dene.",
            11f, Renk.SOLUK
        ).apply { setPadding(0, dp(4), 0, dp(4)) })
        ic.addView(dugme("Uygulama bilgisi") {
            try { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) } catch (_: Exception) {}
        })

        ic.addView(etiket("2) Mikrofon (konuşarak komut vermek için)"))
        mikDurum = metin("", 13f, Renk.YAZI)
        ic.addView(mikDurum)
        ic.addView(dugme("Mikrofon izni ver") {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 8)
        }.apply { (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(6) })

        ic.addView(etiket("3) Telefon erişimi (Klavye ve fare erişiminin karşılığı)"))
        val sev = Spinner(this)
        sev.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, PilotSeviye.adlar)
        sev.setSelection(depo.seviye)
        sev.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, i: Int, id: Long) { depo.seviye = i }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        ic.addView(sev)
        ic.addView(metin(
            "Kapalı: Pilot hiçbir şey yapmaz. Yalnızca izle: yapmaz, sadece konuşur. Her adımda sor: her dokunuş, yazı ve uygulama açma için Evet/Hayır sorar (önerilen). " +
                "Tam erişim: sormadan yapar; yalnızca silme/gönderme/ödeme gibi riskli adımlarda ve sistem ayarlarında yine sorar.",
            11f, Renk.SOLUK
        ).apply { setPadding(0, dp(4), 0, 0) })

        ic.addView(CheckBox(this).apply {
            text = "Ekran yazılarının seçtiğim model sağlayıcısına gönderilmesini kabul ediyorum"
            setTextColor(Renk.YAZI)
            isChecked = depo.pilotOnay
            setOnCheckedChangeListener { _, v -> depo.pilotOnay = v }
            setPadding(0, dp(12), 0, dp(4))
        })
        ic.addView(metin("Parola yazma: Android'de bilerek yok. Pilot parola alanını görmez ve yazmaz; parolayı sen yazarsın.", 11f, Renk.SOLUK))

        val satir = LinearLayout(this).apply { setPadding(0, dp(14), 0, 0) }
        satir.addView(dugme("Bağlantıyı dene") { dene() }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        satir.addView(dugme("Kaydet", true) { kaydet(true) }.apply {
            (layoutParams as? LinearLayout.LayoutParams)?.leftMargin = dp(8)
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(8) })
        ic.addView(satir)

        durum = metin("", 13f, Renk.SOLUK).apply { setPadding(0, dp(12), 0, 0) }
        ic.addView(durum)

        ic.addView(metin(
            "Kaynak ve teşekkür: Open Mertixtan, Mertixtan Studios yapımıdır; Open Ultron (Nitish, Apache-2.0) projesinden esinlenmiştir.\n" +
                "github.com/MertixtanStudios/open-mertixtan",
            11f, Renk.SOLUK
        ).apply { setPadding(0, dp(24), 0, 0) })

        kok.addView(ScrollView(this).apply { addView(ic) })
        setContentView(kok)

        saglayiciGoster(depo.saglayici, ilk = true)
        secici.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, i: Int, id: Long) {
                if (yukleniyor) { yukleniyor = false; return }
                saglayiciGoster(i, ilk = false)
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
    }

    override fun onResume() {
        super.onResume()
        pilotYenile()
    }

    override fun onRequestPermissionsResult(kod: Int, izinler: Array<out String>, sonuc: IntArray) {
        super.onRequestPermissionsResult(kod, izinler, sonuc)
        pilotYenile()
    }

    private fun pilotYenile() {
        val acik = PilotHizmeti.acikMi(this)
        pilotDurum.text = if (acik) "✔ Açık: Mertixtan Pilot ekranı okuyabilir." else "✘ Kapalı: Pilot ekranı göremez. Aşağıdan aç."
        pilotDurum.setTextColor(if (acik) Renk.VURGU else Renk.HATA)
        val mik = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        mikDurum.text = if (mik) "✔ Mikrofon izni verildi (yalnızca 🎤'a basınca dinler)." else "✘ Mikrofon izni yok: yazarak kullanabilirsin."
        mikDurum.setTextColor(if (mik) Renk.VURGU else Renk.SOLUK)
    }

    private fun etiket(t: String) = metin(t, 13f, Renk.SOLUK, true).apply { setPadding(0, dp(10), 0, dp(4)) }

    private fun saglayiciGoster(i: Int, ilk: Boolean) {
        val s = SAGLAYICILAR[i]
        bilgi.text = s.bilgi
        if (!ilk) { adres.setText(s.adres); model.setText(s.model); anahtar.setText("") }
        adres.isEnabled = i == SAGLAYICILAR.size - 1
        adres.alpha = if (adres.isEnabled) 1f else 0.6f
        anahtar.visibility = if (s.anahtar || i == SAGLAYICILAR.size - 1) View.VISIBLE else View.GONE
    }

    private fun kaydet(kapat: Boolean): Boolean {
        val i = secici.selectedItemPosition
        val a = adres.text.toString().trim().trimEnd('/')
        if (a.isEmpty() || !(a.startsWith("https://") || a.startsWith("http://"))) {
            durum.setTextColor(Renk.HATA); durum.text = "Sunucu adresi https:// ya da http:// ile başlamalı."; return false
        }
        if (model.text.toString().isBlank()) {
            durum.setTextColor(Renk.HATA); durum.text = "Bir model adı yaz ya da 'Modelleri getir'e bas."; return false
        }
        if (SAGLAYICILAR[i].anahtar && anahtar.text.toString().isBlank()) {
            durum.setTextColor(Renk.HATA); durum.text = "Bu sağlayıcı için API anahtarı gerekli."; return false
        }
        depo.saglayici = i
        depo.adres = a
        depo.model = model.text.toString()
        depo.anahtar = anahtar.text.toString()
        durum.setTextColor(Renk.VURGU); durum.text = "Kaydedildi."
        if (kapat) finish()
        return true
    }

    private fun arka(is_: String, is2: () -> String, bitince: (String, Boolean) -> Unit) {
        durum.setTextColor(Renk.SOLUK); durum.text = is_
        Thread {
            try {
                val s = is2()
                runOnUiThread { bitince(s, true) }
            } catch (e: Exception) {
                runOnUiThread { bitince(e.message ?: "Bir sorun çıktı.", false) }
            }
        }.start()
    }

    private fun modelleriGetir() {
        if (!kaydet(false)) return
        arka("Modeller getiriliyor…", { Api.modeller(depo).joinToString("\n") }) { s, ok ->
            if (!ok) { durum.setTextColor(Renk.HATA); durum.text = s; return@arka }
            val l = s.split("\n").filter { it.isNotBlank() }
            if (l.isEmpty()) { durum.setTextColor(Renk.HATA); durum.text = "Sunucu model listesi vermedi. Adı elle yaz."; return@arka }
            durum.text = "${l.size} model bulundu."
            AlertDialog.Builder(this).setTitle("Model seç").setItems(l.toTypedArray()) { _, i ->
                model.setText(l[i]); durum.setTextColor(Renk.VURGU); durum.text = "Seçildi: ${l[i]}. Kaydet'e bas."
            }.show()
        }
    }

    private fun dene() {
        if (!kaydet(false)) return
        arka("Bağlantı deneniyor… (yerel modelde ilk cevap uzun sürebilir)", { Api.dene(depo) }) { s, ok ->
            durum.setTextColor(if (ok) Renk.VURGU else Renk.HATA)
            durum.text = if (ok) "Çalışıyor. Model dedi ki: $s" else s
        }
    }
}
