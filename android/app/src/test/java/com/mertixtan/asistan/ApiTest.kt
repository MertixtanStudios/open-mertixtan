package com.mertixtan.asistan

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.net.ServerSocket
import kotlin.concurrent.thread

class ApiTest {
    private class A(override val adres: String, override val model: String = "m", override val anahtar: String = "k") : Ayar

    private var sunucu: ServerSocket? = null
    private val gelen = mutableListOf<String>()
    private val basliklar = mutableListOf<String>()

    /** Tek istege tek cevap veren en kucuk HTTP sunucusu. */
    private fun baslat(kod: Int = 200, cevap: String): String {
        val s = ServerSocket(0, 5, java.net.InetAddress.getByName("127.0.0.1"))
        sunucu = s
        thread(isDaemon = true) {
            while (!s.isClosed) {
                val c = try { s.accept() } catch (_: Exception) { break }
                c.use {
                    val g = it.getInputStream()
                    fun satir(): String { val b = StringBuilder(); while (true) { val x = g.read(); if (x < 0 || x == 10) break; if (x != 13) b.append(x.toChar()) }; return b.toString() }
                    val ilk = satir(); var uzun = 0; var yetki = ""
                    while (true) {
                        val h = satir(); if (h.isEmpty()) break
                        if (h.startsWith("Content-Length:", true)) uzun = h.substringAfter(":").trim().toInt()
                        if (h.startsWith("Authorization:", true)) yetki = h.substringAfter(":").trim()
                    }
                    val govde = ByteArray(uzun); var o = 0
                    while (o < uzun) { val n = g.read(govde, o, uzun - o); if (n < 0) break; o += n }
                    gelen.add(ilk.split(" ")[1] + " " + String(govde, Charsets.UTF_8)); basliklar.add(yetki)
                    val b = cevap.toByteArray(Charsets.UTF_8)
                    val o2 = it.getOutputStream()
                    o2.write("HTTP/1.1 $kod X\r\nContent-Length: ${b.size}\r\nConnection: close\r\n\r\n".toByteArray())
                    o2.write(b); o2.flush()
                }
            }
        }
        return "http://127.0.0.1:${s.localPort}/v1"
    }

    @After fun kapat() { sunucu?.close() }

    @Test fun ozelAdresler() {
        assertTrue(ozelAdresMi("192.168.1.20")); assertTrue(ozelAdresMi("10.0.0.5"))
        assertTrue(ozelAdresMi("172.16.4.1")); assertTrue(ozelAdresMi("localhost"))
        assertFalse(ozelAdresMi("172.32.0.1")); assertFalse(ozelAdresMi("8.8.8.8")); assertFalse(ozelAdresMi("example.com"))
    }

    @Test fun akisParcaParcaGelirVeTuruncaKarakterBozulmaz() {
        val sse = listOf("Mer", "haba", " şğüİ")
            .joinToString("") { "data: {\"choices\":[{\"delta\":{\"content\":\"$it\"}}]}\n\n" } + "data: [DONE]\n\n"
        val adres = baslat(cevap = sse)
        val parcalar = mutableListOf<String>()
        val tam = Api.sohbet(A(adres), "Sistem", listOf("user" to "selam")) { parcalar.add(it) }
        assertEquals("Merhaba şğüİ", tam)
        assertEquals(3, parcalar.size)
        assertEquals("Bearer k", basliklar[0])
    }

    @Test fun sistemMesajiTekVeBasta() {
        val adres = baslat(cevap = "data: {\"choices\":[{\"delta\":{\"content\":\"x\"}}]}\n\ndata: [DONE]\n\n")
        Api.sohbet(A(adres), "Sistem notu", listOf("user" to "a", "assistant" to "b", "user" to "c")) { }
        val g = JSONObject(gelen[0].substringAfter(" "))
        val roller = (0 until g.getJSONArray("messages").length()).map { g.getJSONArray("messages").getJSONObject(it).getString("role") }
        assertEquals(listOf("system", "user", "assistant", "user"), roller)
        assertEquals(true, g.getBoolean("stream"))
        assertTrue(gelen[0].startsWith("/v1/chat/completions"))
    }

    @Test fun modellerListelenirVeGeminiOnEkiKalkar() {
        val adres = baslat(cevap = "{\"data\":[{\"id\":\"models/gemini-b\"},{\"id\":\"models/gemini-a\"}]}")
        assertEquals(listOf("gemini-a", "gemini-b"), Api.modeller(A(adres)))
    }

    @Test fun hatalarTurkceAnlatilir() {
        for ((kod, parca) in listOf(401 to "API anahtarı", 404 to "Model ya da adres", 429 to "istek sınırı", 500 to "hata veriyor")) {
            val adres = baslat(kod, "{}")
            val e = try { Api.sohbet(A(adres), "s", listOf("user" to "x")) { }; null } catch (e: ApiHatasi) { e }
            assertTrue("$kod -> ${e?.message}", e?.message?.contains(parca) == true)
            sunucu?.close()
        }
    }

    @Test fun bosCevapAnlasilirHata() {
        val adres = baslat(cevap = "data: [DONE]\n\n")
        val e = try { Api.sohbet(A(adres), "s", listOf("user" to "x")) { }; null } catch (e: ApiHatasi) { e }
        assertTrue(e?.message?.contains("boş cevap") == true)
    }

    @Test fun internetteSifresizHttpReddedilir() {
        val e = try { Api.dene(A("http://example.com/v1")); null } catch (e: ApiHatasi) { e }
        assertTrue(e?.message?.contains("Şifresiz http") == true)
    }

    /** Gercek yerel model: MIMO_URL ve MIMO_KEY verilirse (llama.cpp sunucusu) gercek bir cevap ister. */
    @Test fun gercekYerelModel() {
        val adres = System.getenv("MIMO_URL"); assumeTrue(adres != null)
        val ayar = A(adres, "mimo", System.getenv("MIMO_KEY") ?: "")
        val parcalar = mutableListOf<String>()
        val tam = Api.sohbet(ayar, "Sen Mertixtan'sın. Kısa, Türkçe cevap ver.", listOf("user" to "selam, nasılsın?")) { parcalar.add(it) }
        println("GERCEK MODEL (${parcalar.size} parca): $tam")
        assertTrue(tam.isNotBlank() && parcalar.isNotEmpty())
        assertTrue(Api.modeller(ayar).isNotEmpty())
    }
}
