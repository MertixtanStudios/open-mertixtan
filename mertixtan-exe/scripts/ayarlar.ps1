# Open Mertixtan - Model ve API anahtarı ayarları (PowerShell gerekmeden, pencereyle)
# %USERPROFILE%\.openjarvis\cloud-keys.env dosyasını yazar (önce .yedek alır).
. (Join-Path $PSScriptRoot 'ortak.ps1')
Add-Type -AssemblyName System.Windows.Forms, System.Drawing
[Windows.Forms.Application]::EnableVisualStyles()
trap {
  [void][Windows.Forms.MessageBox]::Show("Ayarlar penceresinde hata: $($_.Exception.Message)", 'Mertixtan', 'OK', 'Error')
  break
}

$SAGLAYICILAR = [ordered]@{
  'Gemini (Google, API anahtarı)'         = @{ Tur = 'gemini'; Url = 'https://generativelanguage.googleapis.com/v1beta/openai'; Model = 'gemini-3.8-flash'; Anahtar = $true;  Yerel = $false; Bilgi = 'Ücretsiz anahtar: aistudio.google.com/apikey' }
  'Groq (API anahtarı)'                   = @{ Tur = 'custom'; Url = 'https://api.groq.com/openai/v1'; Model = ''; Anahtar = $true; Yerel = $false; Bilgi = 'Anahtar: console.groq.com/keys. "Modelleri getir" ile modeli seçin.' }
  'MIMO Yerel Sunucu (bu bilgisayar)'     = @{ Tur = 'custom'; Url = "http://127.0.0.1:$MIMO_PORT/v1"; Model = 'mimo'; Anahtar = $false; Yerel = $true; Bilgi = 'Önce Mertixtan.exe > MIMO 2B / MIMO 4B indir.'; Sabit = $MIMO_ANAHTAR }
  'Ollama (bu bilgisayar)'                = @{ Tur = 'custom'; Url = 'http://127.0.0.1:11434/v1'; Model = ''; Anahtar = $false; Yerel = $true; Bilgi = 'Ollama açık olmalı. "Modelleri getir" ile seçin.' }
  'LM Studio (bu bilgisayar)'             = @{ Tur = 'custom'; Url = 'http://127.0.0.1:1234/v1'; Model = ''; Anahtar = $false; Yerel = $true; Bilgi = 'LM Studio > Developer > Start Server açık olmalı.' }
  'Kendi sunucum (OpenAI uyumlu adres)'   = @{ Tur = 'custom'; Url = 'https://'; Model = ''; Anahtar = $true; Yerel = $false; Bilgi = 'Adres .../v1 ile bitmeli. Anahtar yoksa boş bırakın.' }
}

$mavi = [Drawing.Color]::FromArgb(47, 139, 255)
$arka = [Drawing.Color]::FromArgb(11, 18, 32)
$kutu = [Drawing.Color]::FromArgb(18, 30, 52)
$yazi = [Drawing.Color]::FromArgb(230, 237, 247)
$soluk = [Drawing.Color]::FromArgb(150, 168, 196)

$f = New-Object Windows.Forms.Form
$f.Text = 'Mertixtan - Model ve API anahtarı'
$f.StartPosition = 'CenterScreen'; $f.FormBorderStyle = 'FixedDialog'; $f.MaximizeBox = $false
$f.ClientSize = New-Object Drawing.Size(560, 520); $f.BackColor = $arka; $f.ForeColor = $yazi
$f.Font = New-Object Drawing.Font('Segoe UI', 10)

function Etiket($metin, $x, $y, $w = 520, $renk = $yazi, $boy = 10, $kalin = $false) {
  $l = New-Object Windows.Forms.Label
  $l.Text = $metin; $l.Location = New-Object Drawing.Point($x, $y); $l.Size = New-Object Drawing.Size($w, 22)
  $l.ForeColor = $renk; $l.Font = New-Object Drawing.Font('Segoe UI', $boy, $(if ($kalin) { [Drawing.FontStyle]::Bold } else { [Drawing.FontStyle]::Regular }))
  $f.Controls.Add($l); return $l
}
function Kutu($x, $y, $w) {
  $t = New-Object Windows.Forms.TextBox
  $t.Location = New-Object Drawing.Point($x, $y); $t.Size = New-Object Drawing.Size($w, 26)
  $t.BackColor = $kutu; $t.ForeColor = $yazi; $t.BorderStyle = 'FixedSingle'
  $f.Controls.Add($t); return $t
}
function Dugme($metin, $x, $y, $w, $ana = $false) {
  $b = New-Object Windows.Forms.Button
  $b.Text = $metin; $b.Location = New-Object Drawing.Point($x, $y); $b.Size = New-Object Drawing.Size($w, 32)
  $b.FlatStyle = 'Flat'; $b.FlatAppearance.BorderColor = $mavi
  $b.BackColor = $(if ($ana) { $mavi } else { $kutu }); $b.ForeColor = [Drawing.Color]::White
  $f.Controls.Add($b); return $b
}

[void](Etiket 'MERTIXTAN // MODEL' 20 14 520 $mavi 11 $true)
[void](Etiket 'Yapay zekâ nereden çalışsın?' 20 46)
$cmb = New-Object Windows.Forms.ComboBox
$cmb.DropDownStyle = 'DropDownList'; $cmb.Location = New-Object Drawing.Point(20, 70); $cmb.Size = New-Object Drawing.Size(520, 28)
$cmb.BackColor = $kutu; $cmb.ForeColor = $yazi; $cmb.FlatStyle = 'Flat'
foreach ($k in $SAGLAYICILAR.Keys) { [void]$cmb.Items.Add($k) }
$f.Controls.Add($cmb)
$bilgi = Etiket '' 20 102 520 $soluk 9

[void](Etiket 'Adres' 20 132)
$txtUrl = Kutu 20 156 520
[void](Etiket 'API anahtarı' 20 192)
$txtKey = Kutu 20 216 430; $txtKey.UseSystemPasswordChar = $true
$chkGoster = New-Object Windows.Forms.CheckBox
$chkGoster.Text = 'Göster'; $chkGoster.Location = New-Object Drawing.Point(460, 218); $chkGoster.Size = New-Object Drawing.Size(80, 24)
$f.Controls.Add($chkGoster)
$chkGoster.Add_CheckedChanged({ $txtKey.UseSystemPasswordChar = -not $chkGoster.Checked })

[void](Etiket 'Model' 20 252)
$cmbModel = New-Object Windows.Forms.ComboBox
$cmbModel.Location = New-Object Drawing.Point(20, 276); $cmbModel.Size = New-Object Drawing.Size(360, 28)
$cmbModel.BackColor = $kutu; $cmbModel.ForeColor = $yazi
$f.Controls.Add($cmbModel)
$btnGetir = Dugme 'Modelleri getir' 390 274 150

$chkTr = New-Object Windows.Forms.CheckBox
$chkTr.Text = 'Türkçe konuş ve dinle (ilk seferde Türkçe ses modeli ~460 MB iner)'
$chkTr.Location = New-Object Drawing.Point(20, 318); $chkTr.Size = New-Object Drawing.Size(520, 24)
$f.Controls.Add($chkTr)
$chkPilot = New-Object Windows.Forms.CheckBox
$chkPilot.Text = 'Bilgisayar işlerini otomatik Pilot ile yap ("pilot mode" demeye gerek yok)'
$chkPilot.Location = New-Object Drawing.Point(20, 346); $chkPilot.Size = New-Object Drawing.Size(520, 24)
$f.Controls.Add($chkPilot)

$durum = Etiket '' 20 382 520 $soluk 9
$durum.Size = New-Object Drawing.Size(520, 64)
$btnTest = Dugme 'Bağlantıyı dene' 20 460 160
$btnKaydet = Dugme 'Kaydet ve Mertixtan''ı yeniden başlat' 250 460 290 $true

function Secili { $SAGLAYICILAR[[string]$cmb.SelectedItem] }
function Baslik {
  $s = Secili; $h = @{}
  $k = $txtKey.Text.Trim()
  if (-not $k -and $s.Sabit) { $k = $s.Sabit }
  if ($k) { $h['Authorization'] = "Bearer $k" }
  return $h
}
function AdresTemiz { $txtUrl.Text.Trim().TrimEnd('/') }

$cmb.Add_SelectedIndexChanged({
  $s = Secili
  $bilgi.Text = $s.Bilgi
  $txtUrl.Text = $s.Url; $txtUrl.ReadOnly = ($s.Tur -eq 'gemini')
  $txtKey.Enabled = $s.Anahtar
  if (-not $s.Anahtar) { $txtKey.Text = '' }
  $cmbModel.Items.Clear(); $cmbModel.Text = $s.Model
  $durum.Text = ''
})

$btnGetir.Add_Click({
  $durum.ForeColor = $soluk; $durum.Text = 'Modeller getiriliyor...'; $f.Refresh()
  try {
    $r = Invoke-RestMethod -Uri "$(AdresTemiz)/models" -Headers (Baslik) -TimeoutSec 20
    $adlar = @($r.data | ForEach-Object { $_.id } | Where-Object { $_ } | Sort-Object)
    $cmbModel.Items.Clear(); foreach ($a in $adlar) { [void]$cmbModel.Items.Add(($a -replace '^models/', '')) }
    if ($adlar.Count -and -not $cmbModel.Text) { $cmbModel.SelectedIndex = 0 }
    $durum.ForeColor = $mavi; $durum.Text = "$($adlar.Count) model bulundu. Listeden seçin."
  } catch {
    $durum.ForeColor = [Drawing.Color]::Salmon; $durum.Text = "Modeller alınamadı: $($_.Exception.Message)"
  }
})

$btnTest.Add_Click({
  if (-not $cmbModel.Text.Trim()) { $durum.ForeColor = [Drawing.Color]::Salmon; $durum.Text = 'Önce bir model seçin.'; return }
  $durum.ForeColor = $soluk; $durum.Text = 'Deneniyor (yerel modellerde 1-2 dakika sürebilir)...'; $f.Refresh()
  $govde = @{ model = $cmbModel.Text.Trim(); max_tokens = 40; messages = @(@{ role = 'user'; content = 'Tek kısa cümleyle Türkçe merhaba de.' }) } | ConvertTo-Json -Depth 5
  try {
    $r = Invoke-RestMethod -Uri "$(AdresTemiz)/chat/completions" -Method Post -ContentType 'application/json; charset=utf-8' -Headers (Baslik) -Body ([Text.Encoding]::UTF8.GetBytes($govde)) -TimeoutSec 300
    $durum.ForeColor = $mavi; $durum.Text = "Çalışıyor. Cevap: $($r.choices[0].message.content)"
  } catch {
    $ayr = if ($_.ErrorDetails) { $_.ErrorDetails.Message } else { $_.Exception.Message }
    $durum.ForeColor = [Drawing.Color]::Salmon; $durum.Text = "Olmadı: $ayr"
  }
})

$btnKaydet.Add_Click({
  $s = Secili; $model = $cmbModel.Text.Trim(); $key = $txtKey.Text.Trim(); $url = AdresTemiz
  if (-not $model) { $durum.ForeColor = [Drawing.Color]::Salmon; $durum.Text = 'Bir model seçin ya da yazın.'; return }
  if ($s.Anahtar -and $s.Tur -eq 'gemini' -and -not $key) { $durum.ForeColor = [Drawing.Color]::Salmon; $durum.Text = 'Gemini için API anahtarı gerekli.'; return }
  if ($url -notmatch '^https?://') { $durum.ForeColor = [Drawing.Color]::Salmon; $durum.Text = 'Adres http:// ya da https:// ile başlamalı.'; return }
  $ayarla = @{ ULTRON_NAME = 'Mertixtan'; ULTRON_BRAIN_MODEL = $model; ULTRON_AUTO_PILOT = $(if ($chkPilot.Checked) { '1' } else { '0' }) }
  $sil = @()
  if ($s.Tur -eq 'gemini') {
    $ayarla += @{ ULTRON_PROVIDER = 'gemini'; GEMINI_API_KEY = $key }
    $sil += 'ULTRON_API_BASE', 'ULTRON_PILOT_READ_S'
  } else {
    if (-not $key) { $key = $(if ($s.Sabit) { $s.Sabit } else { 'yerel' }) }  # bos anahtar basligi bazi sunucularda hata verir
    $ayarla += @{ ULTRON_PROVIDER = 'custom'; ULTRON_API_BASE = $url; ULTRON_API_KEY = $key; ULTRON_PILOT_MODEL = $model }
    if ($s.Yerel) { $ayarla['ULTRON_PILOT_READ_S'] = '180' } else { $sil += 'ULTRON_PILOT_READ_S' }
  }
  if ($chkTr.Checked) {
    $ayarla += @{ ULTRON_LANG = 'tr'; ULTRON_STT_LANG = 'tr'; ULTRON_DESKTOP_STT = 'small'; ULTRON_VOICE = 'tr-TR-AhmetNeural' }
  } else {
    $ayarla += @{ ULTRON_LANG = 'en'; ULTRON_STT_LANG = 'en' }
    $sil += 'ULTRON_DESKTOP_STT', 'ULTRON_VOICE'
  }
  try {
    EnvYaz $ayarla $sil
    $durum.ForeColor = $mavi; $durum.Text = 'Kaydedildi (eski dosya: cloud-keys.env.yedek). Mertixtan yeniden başlatılıyor...'; $f.Refresh()
    MertixtanDurdur
    try { MertixtanBaslat } catch { $durum.Text = "Kaydedildi. $($_.Exception.Message)"; return }
    $f.Close()
  } catch { $durum.ForeColor = [Drawing.Color]::Salmon; $durum.Text = "Kaydedilemedi: $($_.Exception.Message)" }
})

# Mevcut ayarlari yukle
$d = EnvOku
$secim = 'Gemini (Google, API anahtarı)'
if ($d['ULTRON_PROVIDER'] -eq 'custom') {
  $b = [string]$d['ULTRON_API_BASE']
  $secim = switch -Regex ($b) {
    'groq\.com' { 'Groq (API anahtarı)' }
    ":$MIMO_PORT" { 'MIMO Yerel Sunucu (bu bilgisayar)' }
    ':11434' { 'Ollama (bu bilgisayar)' }
    ':1234' { 'LM Studio (bu bilgisayar)' }
    default { 'Kendi sunucum (OpenAI uyumlu adres)' }
  }
}
$cmb.SelectedItem = $secim
if ($d['ULTRON_PROVIDER'] -eq 'custom') {
  if ($d['ULTRON_API_BASE']) { $txtUrl.Text = $d['ULTRON_API_BASE'] }
  if ($SAGLAYICILAR[$secim].Anahtar -and $d['ULTRON_API_KEY']) { $txtKey.Text = $d['ULTRON_API_KEY'] }
} elseif ($d['GEMINI_API_KEY']) { $txtKey.Text = $d['GEMINI_API_KEY'] }
if ($d['ULTRON_BRAIN_MODEL']) { $cmbModel.Text = $d['ULTRON_BRAIN_MODEL'] }
$chkTr.Checked = (-not $d.Contains('ULTRON_LANG')) -or ([string]$d['ULTRON_LANG']).StartsWith('tr')
$chkPilot.Checked = ($d['ULTRON_AUTO_PILOT'] -ne '0')

[void]$f.ShowDialog()
