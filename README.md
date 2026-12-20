# Open Mertixtan

**Mertixtan Studios** tarafından hazırlanmış, Türkçe konuşan bir Windows asistanı.
Sesle soru sorarsın, cevap verir; bilgisayarda bir iş istersen **Pilot** fareyi ve
klavyeyi kendisi kullanarak yapar. "Pilot mode" demene gerek yok: bilgisayar
işi olan istekler Pilot'a kendiliğinden gider.

> Open Mertixtan, Nitish'in [Open Ultron](https://github.com/codeWithNitish01/OpenUltron)
> projesi üzerine kuruludur (Apache-2.0). Lisans ve telif bildirimleri
> [LICENSE](LICENSE) ve [NOTICE](NOTICE) dosyalarındadır; yapılan değişiklikler
> [MERTIXTAN-CHANGES.md](MERTIXTAN-CHANGES.md) dosyasındadır.

## İndir ve kur (Windows 10/11)

1. [Releases](https://github.com/MertixtanStudios/open-mertixtan/releases/tag/mertixtan-exe)
   sayfasından **Open-Mertixtan.zip** dosyasını indir, içindeki **Mertixtan.exe**'yi çalıştır.
   EXE imzasız olduğu için Windows SmartScreen uyarı verebilir: "Ek bilgi → Yine de çalıştır".
2. **Kur / Güncelle**: Git, uv ve Node.js yoksa winget ile kurar, Open Ultron'u indirir
   ve Mertixtan değişikliklerini uygular. İlk kurulum birkaç dakika sürer.
3. **Model ve API anahtarı**: Gemini, Groq, MIMO (yerel), Ollama, LM Studio ya da kendi
   sunucunu seç. "Modelleri getir" sunucudaki modelleri listeler, "Bağlantıyı dene" anahtarı dener.
4. İstersen **MIMO 2B indir** (daha hızlı) ya da **MIMO 4B indir** (daha akıllı).
   Model dosyası SHA-256 ile doğrulanır ve bilgisayarında yerel bir sunucu olarak çalışır.

İlk Türkçe konuşmada konuşma tanıma modeli (Whisper "small", yaklaşık 460 MB) bir kez iner.

## Android (telefon) uygulaması

[Releases](https://github.com/MertixtanStudios/open-mertixtan/releases/tag/mertixtan-apk) sayfasından
**Mertixtan-Asistan.apk** dosyasını indirip kur ("bilinmeyen kaynaklardan yükleme" izni istenebilir).

- **Sohbet:** Türkçe; Ayarlar'dan Gemini, Groq ya da kendi sunucunu (OpenAI uyumlu) seç, anahtarı yapıştır, "Modelleri getir".
- **Pilot (Windows'taki Pilot'un telefondaki karşılığı):** Aynı komut dili (`open`, `click`, `type`, `press`, `scroll`, `wait`, `say`, `done`),
  aynı erişim seviyeleri (Kapalı / Yalnızca izle / Her adımda sor / Tam erişim). Ekranı Android **Erişilebilirlik** hizmetiyle okur ve
  dokunur; bu izni Android otomatik vermez, Ayarlar > Pilot bölümünden kendin açarsın. Sohbet ekranındaki **Pilot** düğmesiyle açılır,
  ekranın üstünde **Durdur** düğmesi çıkar. Parola alanlarını görmez ve parola yazmaz. Silme, gönderme, ödeme gibi adımlarda, sistem ayarlarında
  ve izin ekranlarında Tam erişimde bile her seferinde sorar. Ekran yazıları seçtiğin model sağlayıcısına gönderilir (ilk kullanımda onay istenir).
- **Mikrofon:** 🎤'a basınca izin istenir; yalnızca basılıyken dinler.
- **İzinler:** İnternet, mikrofon (sen basınca), Erişilebilirlik (sen açarsın). Başka izin yok.
- **Yok:** el hareketleri (kamera) ve telefonda çalışan yerel MIMO modeli bu sürümde yok. MIMO, bilgisayarda yalnızca o bilgisayara açık çalışır.
- Her derlemede yeni bir imza anahtarı kullanıldığı için güncellerken önce eski sürümü kaldırman gerekir.

## Özellikler

- **Türkçe**: Türkçe anlar ve Türkçe konuşur; uyandırma kelimesi "Mertixtan".
- **Otomatik Pilot**: "hesap makinesini aç" gibi istekler kendiliğinden Pilot'a gider.
- **Pilot çubuğu**: mikrofon düğmesi, yazma düğmesi ve cevabın kısa yazısı Pilot'un altında görünür.
- **Klavye ve fare erişimi**: Kapalı, Yalnızca izle, Her adımda sor, Tam kontrol.
- **Şifre yazma izni**: varsayılan olarak kapalı. Açıksa her seferinde sorar; şifreyi sen
  gizli bir kutuya yazarsın, kayıtlara ve cevap metnine girmez.
- **El hareketleri**: kamerayla el şekli tanıma (yalnızca kamera izni verirsen). Hareket
  ekleyebilir, düzenleyebilir, her harekete bir iş atayabilirsin (durdur, sor, komut).
- **Özellikler** bölümü: parmak ucu, nesne etiketleri, uyandırma kelimesi, söz kesme aç/kapat.
- Mavi arayüz.

## Bilinmesi gerekenler

- Küçük yerel modeller (MIMO 2B/4B) Pilot için yavaş ve zayıf kalabilir; uzun işlerde
  Gemini ya da Groq daha iyi sonuç verir.
- Kurulum, GitHub'ın Windows makinesinde otomatik olarak denenir. Her bilgisayarda
  aynı çalışacağının garantisi yoktur.
- Arayüzde hâlâ İngilizce kalan bazı yazılar var.

## Geliştiriciler için

- Kaynak kod bu deponun kökündedir (Open Ultron + Mertixtan değişiklikleri).
- `mertixtan-exe/`: Mertixtan.exe'nin C# kaynağı ve içine gömülen betikler.
  `.github/workflows/derle-mertixtan.yml` EXE'yi derler, gerçek kurulumu Windows'ta dener
  ve `mertixtan-exe` sürümüne yükler.

Lisans: Apache-2.0. Yapımcı: [Mertixtan Studios](https://github.com/MertixtanStudios).
