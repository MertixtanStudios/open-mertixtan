package com.mertixtan.asistan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PilotTest {
    /** Sahte telefon: yapilan her sey kaydedilir, ekran siradaki metin olur. */
    private class Sahte(var ekranlar: MutableList<String>, var paket: String = "com.ornek.hesap") : Cihaz {
        val yapilan = mutableListOf<String>()
        override fun ekran() = if (ekranlar.size > 1) ekranlar.removeAt(0) else ekranlar[0]
        override fun ad(id: Int) = mapOf(1 to "Gönder", 2 to "Hesapla")[id] ?: ""
        override fun uygulama() = paket
        override fun ac(ad: String) = "Açıldı: $ad".also { yapilan.add("ac:$ad") }
        override fun tikla(k: Komut.Tikla) = "Dokundum".also { yapilan.add("tikla:${k.id ?: k.ad}") }
        override fun yaz(k: Komut.Yaz) = "Yazdım.".also { yapilan.add("yaz:${k.metin}") }
        override fun tus(tus: String) = "Bastım".also { yapilan.add("tus:$tus") }
        override fun kaydir(asagi: Boolean) = "Kaydırdım".also { yapilan.add("kaydir:$asagi") }
    }

    private class Yuz(val evet: Boolean = true) : PilotYuzu {
        val sorular = mutableListOf<String>()
        var dur = false
        override fun durum(t: String) {}
        override fun onay(soru: String): Boolean { sorular.add(soru); return evet }
        override fun durduruldu() = dur
    }

    /** Her model turunda siradaki cevabi, kucuk parcalar halinde verir. */
    private fun motor(c: Sahte, y: Yuz, seviye: Int, cevaplar: List<String>, soz: MutableList<String>): PilotMotoru {
        val sira = cevaplar.toMutableList()
        return PilotMotoru(c, y, seviye, { _, _, parca ->
            val t = if (sira.isNotEmpty()) sira.removeAt(0) else ""
            t.chunked(5).forEach(parca)
        }, { soz.add(it) }, { })
    }

    @Test fun komutlariAyristirir() {
        assertEquals(Komut.Ac("Hesap Makinesi"), PilotKomut.coz("open \"Hesap Makinesi\""))
        assertEquals(Komut.Tikla(12, "", false, false), PilotKomut.coz("click #12"))
        assertEquals(Komut.Tikla(null, "Ara", false, true), PilotKomut.coz("click \"Ara (Button)\" long"))
        assertEquals(Komut.Tikla(null, "Çift tık", false, false), PilotKomut.coz("click \"Çift tık\""))  // alinti icindeki sozcuk kipi degistirmez
        assertEquals(Komut.Yaz("merhaba \"sen\"", 3), PilotKomut.coz("type #3 \"merhaba \\\"sen\\\"\""))
        assertEquals(Komut.Tus("enter"), PilotKomut.coz("press Enter"))
        assertEquals(Komut.Kaydir(false), PilotKomut.coz("scroll up"))
        assertEquals(Komut.Kaydir(true), PilotKomut.coz("scroll down"))
        assertEquals(Komut.Bekle(3000), PilotKomut.coz("wait 9000"))
        assertEquals(Komut.Bitti("Tamam."), PilotKomut.coz("`done \"Tamam.\"`"))
        assertNull(PilotKomut.coz("Şimdi tıklayacağım")); assertNull(PilotKomut.coz("click")); assertNull(PilotKomut.coz(""))
        assertTrue(PilotKomut.siteMi("github.com")); assertTrue(PilotKomut.siteMi("https://x.org/a")); assertFalse(PilotKomut.siteMi("Hesap Makinesi"))
    }

    @Test fun satirlarTamamlanirTamamlanmazVerilir() {
        val l = mutableListOf<String>()
        val b = SatirBirlestir { l.add(it) }
        listOf("cli", "ck #1\nty", "pe \"a\"\n", "done").forEach { b.ekle(it) }
        assertEquals(listOf("click #1", "type \"a\""), l)
        b.bitir()
        assertEquals("done", l.last())
    }

    @Test fun sayilarEkrandaGorunduguMuKontrolEdilir() {
        assertTrue(PilotMotoru.goruldu("12 + 30 = 42.", "\"Ekran 42\", \"İfade 12 + 30=\""))
        assertFalse(PilotMotoru.goruldu("43 eder.", "\"Ekran 42\""))
        assertFalse(PilotMotoru.goruldu("Açıldı.", "x"))
    }

    @Test fun kapaliVeIzleseviyesindeHicbirSeyYapmaz() {
        for (sev in listOf(PilotSeviye.KAPALI, PilotSeviye.IZLE)) {
            val c = Sahte(mutableListOf("x")); val soz = mutableListOf<String>()
            motor(c, Yuz(), sev, listOf("click #1"), soz).calistir("bir şey yap")
            assertTrue(c.yapilan.isEmpty()); assertTrue(soz.single().contains("yapamıyorum"))
        }
    }

    @Test fun herAdimdaSorVeHayirdaYapmaz() {
        val c = Sahte(mutableListOf("ekran")); val y = Yuz(evet = false); val soz = mutableListOf<String>()
        motor(c, y, PilotSeviye.SOR, listOf("open \"Hesap\"\n"), soz).calistir("hesap aç")
        assertEquals(1, y.sorular.size); assertTrue(c.yapilan.isEmpty()); assertEquals("Tamam, yapmadım.", soz.last())
    }

    @Test fun evetDenirseYapar() {
        val c = Sahte(mutableListOf("a", "Ekran 5")); val y = Yuz(true); val soz = mutableListOf<String>()
        motor(c, y, PilotSeviye.SOR, listOf("type \"2+3=\"\n", "done \"2 artı 3, 5 eder.\""), soz).calistir("2 ile 3'ü topla")
        assertEquals(listOf("yaz:2+3="), c.yapilan); assertEquals(1, y.sorular.size)
        assertEquals("2 artı 3, 5 eder.", soz.last())
    }

    @Test fun tamErisimdeSormazAmaRiskliyiSorar() {
        val c = Sahte(mutableListOf("a")); val y = Yuz(true); val soz = mutableListOf<String>()
        motor(c, y, PilotSeviye.TAM, listOf("click \"Hesapla\"\n"), soz).calistir("hesapla") // ad(2)=Hesapla: risksiz
        assertTrue(y.sorular.isEmpty()); assertEquals(listOf("tikla:Hesapla"), c.yapilan)

        val c2 = Sahte(mutableListOf("a")); val y2 = Yuz(false); val soz2 = mutableListOf<String>()
        motor(c2, y2, PilotSeviye.TAM, listOf("click #1\n"), soz2).calistir("mesajı gönder") // ad(1)=Gönder: riskli
        assertEquals(1, y2.sorular.size); assertTrue(c2.yapilan.isEmpty())
    }

    @Test fun sistemAyarlariVeKendiUygulamamizdaTamErisimdeBileSorar() {
        for (paket in listOf("com.android.settings", "com.google.android.permissioncontroller", "com.mertixtan.asistan", "com.android.settings.intelligence")) {
            val c = Sahte(mutableListOf("a"), paket); val y = Yuz(false)
            motor(c, y, PilotSeviye.TAM, listOf("click \"Hesapla\"\n"), mutableListOf()).calistir("x")
            assertEquals(paket, 1, y.sorular.size); assertTrue(c.yapilan.isEmpty())
        }
    }

    @Test fun tiklamadanSonrakiSatirlarYeniEkranGorulmedenCalismaz() {
        val c = Sahte(mutableListOf("birinci", "ikinci")); val soz = mutableListOf<String>()
        motor(c, Yuz(), PilotSeviye.TAM, listOf("click \"Hesapla\"\nclick \"Baska\"\n", "done \"Bitti.\""), soz).calistir("x")
        assertEquals(listOf("tikla:Hesapla"), c.yapilan)
        assertEquals("Bitti.", soz.last())
    }

    @Test fun yaziVeBeklemeAyniTurdeDevamEder() {
        val c = Sahte(mutableListOf("a")); val soz = mutableListOf<String>()
        motor(c, Yuz(), PilotSeviye.TAM, listOf("type \"abc\"\nwait 100\ntype \"d\"\nclick \"Ara\"\n", "done \"Aradım.\""), soz).calistir("ara")
        assertEquals(listOf("yaz:abc", "yaz:d", "tikla:Ara"), c.yapilan)
    }

    @Test fun ayniAdimiUcUncuDefaYapmaz() {
        val c = Sahte(mutableListOf("a")); val soz = mutableListOf<String>()
        motor(c, Yuz(), PilotSeviye.TAM, List(8) { "scroll down\n" }, soz).calistir("x")
        assertEquals(2, c.yapilan.size); assertTrue(soz.last().contains("tekrar"))
    }

    @Test fun durdurmaIsiHemenKesar() {
        val c = Sahte(mutableListOf("a")); val y = Yuz(); y.dur = true; val soz = mutableListOf<String>()
        motor(c, y, PilotSeviye.TAM, listOf("click \"Hesapla\"\n"), soz).calistir("x")
        assertTrue(c.yapilan.isEmpty()); assertTrue(soz.last().contains("Durdurdun"))
    }

    @Test fun modelKomutYazmazsaSessizceBitmez() {
        val c = Sahte(mutableListOf("a")); val soz = mutableListOf<String>()
        motor(c, Yuz(), PilotSeviye.TAM, listOf("Tabii, hemen yapıyorum!"), soz).calistir("x")
        assertTrue(soz.single().contains("çıkaramadım"))
    }

    @Test fun eylemSonrasiYanlisBittiyiEkranGormeyeceginiSoyleyerekReddeder() {
        // 43 ekranda yok: ikinci turda model yeniden bakar, dogru cevabi verir
        val c = Sahte(mutableListOf("a", "Ekran 5", "Ekran 5")); val soz = mutableListOf<String>()
        motor(c, Yuz(), PilotSeviye.TAM, listOf("type \"2+3=\"\ndone \"Sonuc 43\"", "done \"Sonuç 5.\""), soz).calistir("topla")
        assertEquals("Sonuç 5.", soz.last()); assertEquals(1, soz.size)
    }

    @Test fun riskliSozcukler() {
        assertTrue(PilotMotoru.riskliMi("Gönder")); assertTrue(PilotMotoru.riskliMi("Hesabı sil"))
        assertTrue(PilotMotoru.riskliMi("Ödeme yap")); assertTrue(PilotMotoru.riskliMi("Uninstall"))
        assertFalse(PilotMotoru.riskliMi("Ara")); assertFalse(PilotMotoru.riskliMi("Hesap makinesi"))
    }

    /** Gercek yerel modelle (MIMO_URL/MIMO_KEY verilirse): model gercekten bu dilde komut yaziyor mu? */
    @Test fun gercekModelKomutYazar() {
        val url = System.getenv("MIMO_URL"); org.junit.Assume.assumeTrue(url != null)
        val ayar = object : Ayar { override val adres = url!!; override val model = "mimo"; override val anahtar = System.getenv("MIMO_KEY") ?: "" }
        val ekran = "Uygulama: Hesap Makinesi (com.ornek.hesap)\n#1 \"Ekran 0\" (Metin)\n#2 \"7\" (Düğme)\n#3 \"+\" (Düğme)\n#4 \"=\" (Düğme)\n"
        val c = Sahte(mutableListOf(ekran, "Uygulama: Hesap Makinesi\n#1 \"Ekran 42\" (Metin)\n#2 \"İfade 12+30=\" (Metin)\n"))
        val soz = mutableListOf<String>()
        PilotMotoru(c, Yuz(true), PilotSeviye.TAM, { sis, m, parca -> Api.sohbet(ayar, sis, m, 0.1, 400, parca) }, { soz.add(it) }, { }).calistir("12 ile 30'u topla")
        println("GERCEK PILOT: yapilan=" + c.yapilan + " soz=" + soz)
        assertTrue(c.yapilan.isNotEmpty()); assertTrue(soz.isNotEmpty())
    }
}
