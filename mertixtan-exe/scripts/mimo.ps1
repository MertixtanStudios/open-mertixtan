# Open Mertixtan - MIMO yerel model indirme (MIMO 2B veya MIMO 4B)
# Modeli Hugging Face'ten indirir, SHA-256 ile dogrular, llama.cpp sunucusunu yalnizca bu
# bilgisayarda (127.0.0.1:8090, anahtarli) baslatir ve Mertixtan'i ona baglar.
#   MIMO 2B: Qwen3.5-2B Q4_K_M, 1,28 GB  - daha hizli, daha zayif
#   MIMO 4B: Qwen3.5-4B Q4_K_M, 2,74 GB  - mertixtanstudios.com'daki MIMO ile ayni model
param([ValidateSet('2b', '4b')][string]$Boyut = '2b', [switch]$Baglama)
. (Join-Path $PSScriptRoot 'ortak.ps1')

$MODELLER = @{
  '2b' = @{ Ad = 'MIMO 2B'; Dosya = 'Qwen3.5-2B-Q4_K_M.gguf'; Boy = 1280835840
            Sha = 'aaf42c8b7c3cab2bf3d69c355048d4a0ee9973d48f16c731c0520ee914699223'
            Url = 'https://huggingface.co/unsloth/Qwen3.5-2B-GGUF/resolve/main/Qwen3.5-2B-Q4_K_M.gguf' }
  '4b' = @{ Ad = 'MIMO 4B'; Dosya = 'Qwen3.5-4B-Q4_K_M.gguf'; Boy = 2740937888
            Sha = '00fe7986ff5f6b463e62455821146049db6f9313603938a70800d1fb69ef11a4'
            Url = 'https://huggingface.co/unsloth/Qwen3.5-4B-GGUF/resolve/main/Qwen3.5-4B-Q4_K_M.gguf' }
}
$LLAMA = @{ cpu = @{ Url = 'https://github.com/ggml-org/llama.cpp/releases/download/b13517/llama-b13517-bin-win-cpu-x64.zip'
                     Sha = 'd8922051ffc4eff0dd0cb9a23d2fb511849cc980c830030008da40e889ddeee3'; Klasor = 'llama' }
            gpu = @{ Url = 'https://github.com/ggml-org/llama.cpp/releases/download/b13517/llama-b13517-bin-win-vulkan-x64.zip'
                     Sha = '2a1700320046a45e821c579513b0c9592fc6e18e6cbd1827b8b3ab9188525c59'; Klasor = 'llama-vulkan' } }
$m = $MODELLER[$Boyut]

function Ozet($yol) { (Get-FileHash -Algorithm SHA256 -Path $yol).Hash.ToLower() }
function Indir($url, $hedef) {
  $curl = Join-Path $env:WINDIR 'System32\curl.exe'
  if (Test-Path $curl) {
    & $curl -fL --retry 5 --retry-delay 3 -C - -o $hedef $url
    if ($LASTEXITCODE -ne 0) { throw "Indirme basarisiz (curl kodu $LASTEXITCODE): $url" }
  } else { Invoke-WebRequest -Uri $url -OutFile $hedef -UseBasicParsing }
}
function LlamaKur($tur) {
  $l = $LLAMA[$tur]; $exe = Join-Path $MIMO "$($l.Klasor)\llama-server.exe"
  if (Test-Path $exe) { return $exe }
  Yaz "  llama.cpp ($tur) indiriliyor..." Yellow
  $zip = Join-Path $MIMO "$($l.Klasor).zip"
  if (Test-Path $zip) { Remove-Item $zip -Force }
  Indir $l.Url $zip
  if ((Ozet $zip) -ne $l.Sha) { Remove-Item $zip -Force; throw "llama.cpp ($tur) SHA-256 ozeti tutmadi; dosya silindi." }
  Expand-Archive -Path $zip -DestinationPath (Join-Path $MIMO $l.Klasor) -Force
  Remove-Item $zip -Force
  if (-not (Test-Path $exe)) { throw 'llama-server.exe arsivde bulunamadi.' }
  Yaz '  dogrulandi.' Green
  return $exe
}
function SunucuDurdur {
  Get-CimInstance Win32_Process -Filter "Name='llama-server.exe'" |
    Where-Object { $_.ExecutablePath -and $_.ExecutablePath.StartsWith($MIMO, [StringComparison]::OrdinalIgnoreCase) } |
    ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
  Start-Sleep -Seconds 2
}
function SunucuBaslat($tur) {
  SunucuDurdur
  $klasor = $LLAMA[$tur].Klasor
  $ek = if ($tur -eq 'gpu') { '-ngl 99' } else { '' }
  $cekirdek = [Math]::Max(2, [Math]::Min(8, [Environment]::ProcessorCount - 1))
  $bat = Join-Path $MIMO 'baslat.bat'
@"
@echo off
title MIMO Yerel Sunucu ($($m.Ad)) - http://127.0.0.1:$MIMO_PORT
cd /d "%~dp0"
echo $($m.Ad) yerel sunucu: http://127.0.0.1:$MIMO_PORT/v1  (model adi: mimo, $tur)
echo Kapatmak icin bu pencereyi kapatin.
"$klasor\llama-server.exe" -m "$($m.Dosya)" --host 127.0.0.1 --port $MIMO_PORT --api-key $MIMO_ANAHTAR --alias mimo --jinja --reasoning off -c 32768 --cache-reuse 256 --threads $cekirdek $ek
pause
"@ | Set-Content -Path $bat -Encoding ASCII
  Start-Process -FilePath $bat -WorkingDirectory $MIMO -WindowStyle Minimized
  for ($i = 0; $i -lt 90; $i++) {
    Start-Sleep -Seconds 2
    try { if ((Invoke-WebRequest -Uri "http://127.0.0.1:$MIMO_PORT/health" -UseBasicParsing -TimeoutSec 3).StatusCode -eq 200) { return $true } } catch { }
  }
  return $false
}

if (-not [Environment]::Is64BitOperatingSystem) { throw 'MIMO 64 bit Windows ister.' }
New-Item -ItemType Directory -Force -Path $MIMO | Out-Null
$gerek = $m.Boy + 300MB
$bos = (Get-PSDrive ($MIMO.Substring(0, 1))).Free
if ($bos -lt $gerek) { throw ("Diskte yer yok: {0:N1} GB gerekir, bos {1:N1} GB." -f ($gerek / 1GB), ($bos / 1GB)) }

Yaz "== $($m.Ad) indiriliyor ==" Cyan
Yaz "Klasor: $MIMO"

Yaz '[1/4] llama.cpp sunucusu' Yellow
[void](LlamaKur 'cpu')
$kartlar = @(Get-CimInstance Win32_VideoController | Where-Object { $_.Name -notmatch 'Basic Display|Remote|Virtual|Parsec|Meta' })
if ($kartlar.Count) { try { [void](LlamaKur 'gpu') } catch { Yaz "  GPU surumu kurulamadi, CPU kullanilacak: $($_.Exception.Message)" DarkYellow } }

Yaz "[2/4] Model ($([Math]::Round($m.Boy / 1GB, 2)) GB; yarida kalirsa tekrar calistirinca devam eder)" Yellow
$model = Join-Path $MIMO $m.Dosya
$kismi = "$model.part"
if (-not ((Test-Path $model) -and ((Get-Item $model).Length -eq $m.Boy))) {
  if (-not ((Test-Path $kismi) -and ((Get-Item $kismi).Length -eq $m.Boy))) { Indir $m.Url $kismi }
  if ((Get-Item $kismi).Length -ne $m.Boy) { throw 'Model boyutu beklenenden farkli; tekrar deneyin.' }
  Yaz '  SHA-256 dogrulaniyor...'
  if ((Ozet $kismi) -ne $m.Sha) { Remove-Item $kismi -Force; throw 'Modelin SHA-256 ozeti tutmadi; dosya silindi.' }
  Move-Item $kismi $model -Force
  Yaz '  dogrulandi.' Green
} else { Yaz '  Zaten indirilmis.' Green }

Yaz '[3/4] Yerel sunucu baslatiliyor' Yellow
$tur = if ($kartlar.Count -and (Test-Path (Join-Path $MIMO 'llama-vulkan\llama-server.exe'))) { 'gpu' } else { 'cpu' }
$ok = SunucuBaslat $tur
if (-not $ok -and $tur -eq 'gpu') { Yaz '  GPU ile acilmadi, CPU deneniyor...' DarkYellow; $tur = 'cpu'; $ok = SunucuBaslat 'cpu' }
if (-not $ok) { throw 'Sunucu acilmadi; kucultulmus siyah penceredeki hataya bakin.' }
Yaz "  Calisiyor ($tur): http://127.0.0.1:$MIMO_PORT/v1" Green
try {
  $ws = New-Object -ComObject WScript.Shell
  $lnk = $ws.CreateShortcut((Join-Path ([Environment]::GetFolderPath('Desktop')) 'MIMO Yerel Sunucu.lnk'))
  $lnk.TargetPath = Join-Path $MIMO 'baslat.bat'; $lnk.WorkingDirectory = $MIMO; $lnk.Save()
} catch { }

Yaz '[4/4] Mertixtan bu modele baglaniyor' Yellow
if ($Baglama) { Yaz '  Atlandi (-Baglama).' DarkYellow }
else {
  EnvYaz @{ ULTRON_PROVIDER = 'custom'; ULTRON_API_BASE = "http://127.0.0.1:$MIMO_PORT/v1"; ULTRON_API_KEY = $MIMO_ANAHTAR
            ULTRON_BRAIN_MODEL = 'mimo'; ULTRON_PILOT_MODEL = 'mimo'; ULTRON_PILOT_READ_S = '180' }
  Yaz '  Baglandi. Degisiklik icin Mertixtan yeniden baslatilmali.' Green
}
Yaz ''
Yaz "== $($m.Ad) HAZIR ==" Green
Yaz 'Not: Kucuk yerel modeller Pilot (fare/klavye) islerinde bulut modellerden zayif ve yavastir.' DarkYellow
Yaz 'Bilgisayar her acildiginda masaustundeki "MIMO Yerel Sunucu" kisayolu ile sunucuyu acin.'
