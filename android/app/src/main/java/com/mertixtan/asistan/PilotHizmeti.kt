package com.mertixtan.asistan

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** Pilot'un sohbet ekranina yazdigi cevaplar: sohbet ekrani kapaliyken gelenler sirada bekler. */
object PilotKutu {
    private val sira = java.util.concurrent.ConcurrentLinkedQueue<String>()
    @Volatile var dinleyici: ((String) -> Unit)? = null
    private val ana = Handler(Looper.getMainLooper())

    fun yaz(t: String) {
        sira.add(t)
        ana.post { bosalt() }
    }

    fun bosalt() {
        val d = dinleyici ?: return
        while (true) d(sira.poll() ?: break)
    }
}

/**
 * Telefonun ekranini okuyan ve dokunan erisilebilirlik hizmeti (Windows'taki UI Automation'in karsiligi).
 * Android bunu uygulamaya otomatik vermez: kullanici Ayarlar > Erisilebilirlik'ten kendi acar.
 * Pilot ile ilgili her sey yalnizca bu hizmet acikken ve kullanici onay verdiyse calisir.
 */
class PilotHizmeti : AccessibilityService() {
    companion object {
        @Volatile var ornek: PilotHizmeti? = null
        private val calisiyor = AtomicBoolean(false)

        fun acikMi(ctx: Context): Boolean {
            if (ornek != null) return true
            val s = try {
                android.provider.Settings.Secure.getString(ctx.contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            } catch (_: Exception) { null } ?: return false
            return s.split(':').any { it.startsWith(ctx.packageName + "/") }
        }

        /** Pilot istegini baslatir. Basarisizsa kullaniciya soylenecek metni dondurur, basariliysa null. */
        fun baslat(ctx: Context, istek: String): String? {
            val depo = Depo(ctx)
            val h = ornek ?: return "Pilot için Erişilebilirlik izni gerekli. Ayarlar > Pilot bölümünden aç."
            if (!depo.pilotOnay) return "Pilot'u kullanmak için Ayarlar > Pilot bölümündeki onayı vermelisin."
            if (depo.seviye <= PilotSeviye.IZLE) return "Telefon erişimi " + (if (depo.seviye == PilotSeviye.KAPALI) "kapalı" else "'Yalnızca izle'") + ". Ayarlar > Pilot bölümünden değiştirebilirsin."
            if (!depo.hazirMi()) return "Önce Ayarlar'dan bir model seç."
            if (!calisiyor.compareAndSet(false, true)) return "Zaten bir işi yapıyorum. Önce 'Durdur'a bas."
            h.durdur.set(false)
            Thread {
                try {
                    val motor = PilotMotoru(
                        h.cihaz, h.yuz, depo.seviye,
                        model = { sistem, mesajlar, parca -> Api.sohbet(depo, sistem, mesajlar, 0.1, 500, parca) },
                        soyle = { t -> h.soyle(t, depo.sesliOku) },
                    )
                    h.kaplama { h.cubukGoster() }
                    motor.calistir(istek)
                } finally {
                    calisiyor.set(false)
                    h.kaplama { h.cubukGizle(5000) }
                }
            }.start()
            return null
        }

        fun durdur() { ornek?.durdur?.set(true) }
        fun calisiyorMu() = calisiyor.get()
    }

    private val ana = Handler(Looper.getMainLooper())
    internal val durdur = AtomicBoolean(false)
    private var ogeler: List<Oge> = emptyList()
    private var kaydirilabilir: List<AccessibilityNodeInfo> = emptyList()
    private var tts: TextToSpeech? = null
    private var ttsHazir = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        ornek = this
        tts = TextToSpeech(this) { d ->
            if (d == TextToSpeech.SUCCESS) {
                val r = tts?.setLanguage(Locale("tr", "TR"))
                ttsHazir = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
            }
        }
    }

    // Olaylari dinlemiyoruz: ekrani yalnizca Pilot istek aldiginda, kendimiz okuruz.
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() { durdur.set(true) }

    override fun onDestroy() {
        ornek = null
        durdur.set(true)
        kaplama { cubukGizle(0); onayGizle() }
        tts?.shutdown()
        super.onDestroy()
    }

    internal fun kaplama(f: () -> Unit) { ana.post(f) }

    internal fun soyle(t: String, sesli: Boolean) {
        PilotKutu.yaz(t)
        kaplama { cubukDurum(t) }
        if (sesli && ttsHazir) tts?.speak(t.take(500), TextToSpeech.QUEUE_FLUSH, null, "pilot")
    }

    // ---- Kullaniciyla konusma: durum cubugu, Durdur, Evet/Hayir ----------------------------------------------

    private var cubuk: View? = null
    private var cubukYazi: TextView? = null
    private var onayKutusu: View? = null
    private val wm get() = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    private fun pencere(ust: Boolean): WindowManager.LayoutParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = (if (ust) Gravity.TOP else Gravity.BOTTOM) or Gravity.CENTER_HORIZONTAL
        y = dp(if (ust) 48 else 72)
    }

    private fun kutu(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(14), dp(8), dp(8), dp(8))
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(0xEE0b1220.toInt()); cornerRadius = dp(22).toFloat(); setStroke(dp(1), 0xFF2f8bff.toInt())
        }
    }

    private fun duguem(t: String, tikla: () -> Unit) = TextView(this).apply {
        text = t; setTextColor(0xFFe6f0ff.toInt()); textSize = 14f
        setPadding(dp(14), dp(8), dp(14), dp(8))
        background = android.graphics.drawable.GradientDrawable().apply { setColor(0xFF1f4fa0.toInt()); cornerRadius = dp(16).toFloat() }
        setOnClickListener { tikla() }
    }

    internal fun cubukGoster() {
        if (cubuk != null) { cubukYazi?.text = "Pilot çalışıyor…"; return }
        val k = kutu()
        val y = TextView(this).apply { text = "Pilot çalışıyor…"; setTextColor(0xFFe6f0ff.toInt()); textSize = 13f; maxWidth = dp(230) }
        k.addView(y)
        k.addView(duguem("Durdur") { durdur.set(true) }, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(10) })
        try { wm.addView(k, pencere(true)); cubuk = k; cubukYazi = y } catch (_: Exception) {}
    }

    internal fun cubukDurum(t: String) { cubukYazi?.text = t.take(120) }

    internal fun cubukGizle(gecikme: Long) {
        ana.postDelayed({
            if (calisiyorMu()) return@postDelayed
            cubuk?.let { try { wm.removeView(it) } catch (_: Exception) {} }
            cubuk = null; cubukYazi = null
        }, gecikme)
    }

    private fun onayGizle() {
        onayKutusu?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        onayKutusu = null
    }

    private val yuz = object : PilotYuzu {
        override fun durum(t: String) { kaplama { cubukDurum(t) } }
        override fun durduruldu() = durdur.get()
        override fun onay(soru: String): Boolean {
            val cevap = CountDownLatch(1)
            var evet = false
            ana.post {
                onayGizle()
                val k = kutu().apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), dp(12)) }
                k.addView(TextView(this@PilotHizmeti).apply { text = soru; setTextColor(0xFFe6f0ff.toInt()); textSize = 15f; maxWidth = dp(300) })
                val sat = LinearLayout(this@PilotHizmeti).apply { gravity = Gravity.END; setPadding(0, dp(10), 0, 0) }
                sat.addView(duguem("Hayır") { onayGizle(); cevap.countDown() })
                sat.addView(duguem("Evet") { evet = true; onayGizle(); cevap.countDown() }, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(10) })
                k.addView(sat)
                try { wm.addView(k, pencere(false)); onayKutusu = k } catch (_: Exception) { cevap.countDown() }
            }
            // 60 saniye icinde evet denmezse hayir sayilir; Durdur da hayirdir
            var kalan = 60
            while (kalan-- > 0 && !cevap.await(1, TimeUnit.SECONDS)) { if (durdur.get()) break }
            ana.post { onayGizle() }
            return evet && !durdur.get()
        }
    }

    // ---- Ekran: numarali ogeler ---------------------------------------------------------------------------------

    private class Oge(val dugum: AccessibilityNodeInfo, val ad: String, val tur: String)

    private fun tur(n: AccessibilityNodeInfo): String {
        val c = n.className?.toString() ?: ""
        return when {
            n.isPassword -> "Parola"
            c.endsWith("EditText") || n.isEditable -> "Yazı alanı"
            c.endsWith("Button") -> "Düğme"
            c.endsWith("Switch") || c.endsWith("ToggleButton") -> "Anahtar"
            c.endsWith("CheckBox") -> "Onay kutusu"
            c.endsWith("RadioButton") -> "Seçenek"
            c.endsWith("ImageView") || c.endsWith("ImageButton") -> "Görsel"
            c.endsWith("TabWidget") || c.endsWith("Tab") -> "Sekme"
            c.endsWith("TextView") -> "Metin"
            n.isScrollable -> "Liste"
            n.isClickable -> "Öğe"
            else -> "Metin"
        }
    }

    private fun gez(n: AccessibilityNodeInfo, liste: MutableList<Oge>, kay: MutableList<AccessibilityNodeInfo>, derin: Int) {
        if (derin > 40 || liste.size >= 150) return
        if (!n.isVisibleToUser) return
        if (n.isScrollable) kay.add(n)
        val ad = when {
            n.isPassword -> "parola alanı (içeriği gizli)"
            else -> (n.text?.takeIf { !n.isShowingHintText }?.toString()
                ?: n.contentDescription?.toString()
                ?: n.hintText?.toString() ?: "")
        }.replace('\n', ' ').trim().take(80)
        val oge = ad.isNotEmpty() || n.isEditable
        if (oge) {
            var son = ad
            if (n.isCheckable) son += if (n.isChecked) " [açık]" else " [kapalı]"
            liste.add(Oge(n, son, tur(n)))
        }
        for (i in 0 until n.childCount) n.getChild(i)?.let { gez(it, liste, kay, derin + 1) }
    }

    private fun uygulamaEtiketi(paket: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(paket, 0)).toString()
    } catch (_: Exception) { paket }

    private val cihaz = object : Cihaz {
        override fun ekran(): String {
            val kok = rootInActiveWindow ?: return "Ekran okunamadı (kilitli olabilir ya da uygulama okumaya izin vermiyor)."
            val liste = ArrayList<Oge>()
            val kay = ArrayList<AccessibilityNodeInfo>()
            gez(kok, liste, kay, 0)
            ogeler = liste
            kaydirilabilir = kay
            val paket = kok.packageName?.toString() ?: ""
            val sb = StringBuilder("Uygulama: ${uygulamaEtiketi(paket)} ($paket)\n")
            if (liste.isEmpty()) sb.append("(ekranda okunabilir öğe yok)\n")
            liste.forEachIndexed { i, o -> sb.append("#${i + 1} \"${o.ad.replace("\"", "'")}\" (${o.tur})\n") }
            if (kay.isNotEmpty()) sb.append("(ekran kaydırılabilir)\n")
            return sb.toString().take(7000)
        }

        override fun ad(id: Int) = ogeler.getOrNull(id - 1)?.ad ?: ""
        override fun uygulama() = rootInActiveWindow?.packageName?.toString() ?: ""

        override fun ac(ad: String): String = acUygulama(ad)

        override fun tikla(k: Komut.Tikla): String {
            val o = bul(k.id, k.ad) ?: return "Bulamadım: ${k.ad.ifEmpty { "#" + k.id }} ekranda yok."
            val tekrar = if (k.cift) 2 else 1
            var tamam = false
            repeat(tekrar) { i ->
                tamam = dokunDugum(o.dugum, k.uzun)
                if (i + 1 < tekrar) Thread.sleep(120)
            }
            return if (tamam) "Dokundum: ${o.ad}" else "Yapamadım: “${o.ad}” öğesine dokunamadım."
        }

        override fun yaz(k: Komut.Yaz): String {
            if (k.metin == "[PASSWORD]") return "Yapamadım: parolayı ben yazmam; parola alanına kendin yaz."
            val n = (k.id?.let { ogeler.getOrNull(it - 1)?.dugum }
                ?: rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                ?: ogeler.firstOrNull { it.dugum.isEditable }?.dugum)
                ?: return "Yapamadım: yazılacak bir alan bulamadım. Önce alana dokun."
            n.refresh()
            if (n.isPassword) return "Yapamadım: bu bir parola alanı. Güvenlik için parola yazmam; sen yaz."
            if (!n.isEditable) return "Yapamadım: bu öğe bir yazı alanı değil."
            n.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            val onceki = if (n.isShowingHintText) "" else n.text?.toString() ?: ""
            val b = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, onceki + k.metin) }
            return if (n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b)) "Yazdım." else "Yapamadım: alana yazılamadı."
        }

        override fun tus(tus: String): String {
            val t = when (tus) { "geri" -> "back"; "ana", "anaekran" -> "home"; "bildirimler" -> "notifications"; else -> tus }
            return when (t) {
                "back" -> glob(GLOBAL_ACTION_BACK, "Geri bastım.")
                "home" -> glob(GLOBAL_ACTION_HOME, "Ana ekrana gittim.")
                "recents" -> glob(GLOBAL_ACTION_RECENTS, "Son uygulamaları açtım.")
                "notifications" -> glob(GLOBAL_ACTION_NOTIFICATIONS, "Bildirimleri açtım.")
                "quicksettings" -> glob(GLOBAL_ACTION_QUICK_SETTINGS, "Hızlı ayarları açtım.")
                "enter" -> {
                    if (Build.VERSION.SDK_INT >= 30) {
                        val f = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                        if (f != null && f.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)) "Enter'a bastım."
                        else "Yapamadım: Enter için odaklı bir alan yok. İlgili düğmeye dokun."
                    } else "Yapamadım: bu Android sürümünde Enter yok. İlgili düğmeye dokun (örn. Ara)."
                }
                else -> "Yapamadım: telefonda böyle bir tuş yok ($tus). Kullanılabilir: back, home, recents, enter, notifications."
            }
        }

        override fun kaydir(asagi: Boolean): String {
            val en = kaydirilabilir.maxByOrNull { n -> val r = Rect(); n.getBoundsInScreen(r); r.width().toLong() * r.height() }
            if (en != null) {
                en.refresh()
                val a = if (asagi) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                if (en.performAction(a)) return if (asagi) "Aşağı kaydırdım." else "Yukarı kaydırdım."
                return "Daha fazla kaydırılamıyor."
            }
            val d = resources.displayMetrics
            val x = d.widthPixels / 2f
            val (y1, y2) = if (asagi) d.heightPixels * 0.7f to d.heightPixels * 0.3f else d.heightPixels * 0.3f to d.heightPixels * 0.7f
            return if (hareket(x, y1, x, y2, 300)) "Kaydırdım." else "Yapamadım: kaydıramadım."
        }
    }

    private fun glob(a: Int, mesaj: String) = if (performGlobalAction(a)) mesaj else "Yapamadım: telefon bu işlemi kabul etmedi."

    private fun norm(s: String) = s.lowercase(Locale("tr", "TR")).replace(Regex("[^\\p{L}\\p{N}]"), "")

    private fun bul(id: Int?, ad: String): Oge? {
        if (id != null) ogeler.getOrNull(id - 1)?.let { return it }
        if (ad.isBlank()) return null
        val h = norm(ad)
        return ogeler.firstOrNull { norm(it.ad) == h } ?: ogeler.firstOrNull { norm(it.ad).contains(h) && h.length >= 2 }
    }

    private fun dokunDugum(n: AccessibilityNodeInfo, uzun: Boolean): Boolean {
        n.refresh()
        var x: AccessibilityNodeInfo? = n
        var basamak = 0
        while (x != null && basamak < 7) {
            if (uzun) { if (x.isLongClickable && x.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)) return true }
            else if (x.isClickable && x.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            x = x.parent; basamak++
        }
        val r = Rect(); n.getBoundsInScreen(r)
        if (r.isEmpty) return false
        return hareket(r.exactCenterX(), r.exactCenterY(), r.exactCenterX(), r.exactCenterY(), if (uzun) 800 else 60)
    }

    private fun hareket(x1: Float, y1: Float, x2: Float, y2: Float, sure: Long): Boolean {
        val yol = Path().apply { moveTo(x1, y1); if (x1 != x2 || y1 != y2) lineTo(x2, y2) }
        val g = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(yol, 0, sure)).build()
        val bitti = CountDownLatch(1)
        var ok = false
        val gonderildi = dispatchGesture(g, object : GestureResultCallback() {
            override fun onCompleted(d: GestureDescription?) { ok = true; bitti.countDown() }
            override fun onCancelled(d: GestureDescription?) { bitti.countDown() }
        }, null)
        if (!gonderildi) return false
        bitti.await(3, TimeUnit.SECONDS)
        return ok
    }

    private fun acUygulama(ad: String): String {
        try {
            if (PilotKomut.siteMi(ad)) {
                val adres = if (ad.startsWith("http")) ad else "https://$ad"
                val i = Intent(Intent.ACTION_VIEW, Uri.parse(adres)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(i)
                return "Açıldı: $adres"
            }
            val h = norm(ad)
            val l = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val uygulamalar = packageManager.queryIntentActivities(l, 0).map { Triple(norm(it.loadLabel(packageManager).toString()), it.loadLabel(packageManager).toString(), it.activityInfo.packageName) }
            val s = uygulamalar.firstOrNull { it.first == h }
                ?: uygulamalar.firstOrNull { it.first.startsWith(h) }
                ?: uygulamalar.firstOrNull { h.length >= 3 && it.first.contains(h) }
                ?: uygulamalar.firstOrNull { h.length >= 3 && norm(it.third).contains(h) }
                ?: return "Bulamadım: “$ad” adında yüklü bir uygulama yok."
            val i = packageManager.getLaunchIntentForPackage(s.third) ?: return "Yapamadım: ${s.second} açılamadı."
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(i)
            return "Açıldı: ${s.second}"
        } catch (e: Exception) {
            return "Yapamadım: açılamadı (${e.message ?: e.javaClass.simpleName})."
        }
    }
}
