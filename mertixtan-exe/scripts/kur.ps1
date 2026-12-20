# Open Mertixtan - kurulum ve guncelleme (Windows 10/11)
# Open Ultron'u (Apache-2.0, github.com/codeWithNitish01/OpenUltron) bilinen bir surumde
# indirir ve Mertixtan degisikliklerini (mertixtan.patch) uygular. Kisisel ayarlariniz
# (%USERPROFILE%\.openjarvis) silinmez; klasordeki kendi degisiklikleriniz 'git stash' ile saklanir.
param([switch]$Sessiz, [switch]$BaslatmaSorma)
. (Join-Path $PSScriptRoot 'ortak.ps1')

$KAYNAK = 'https://github.com/codeWithNitish01/OpenUltron.git'
$TABAN  = '3fd7ad9bf5674bc1758ddd3f2faf1a9da2704c50'
$YAMA   = Join-Path $PSScriptRoot 'mertixtan.patch'
$YENI_DOSYALAR = @('src/ultron/server/pc_access.py', 'frontend/src/lib/gestures.ts', 'tests/test_pc_access.py', 'tests/server/test_brain_failures.py')
# En yeni Mertixtan degisiklikleri (ayni depo); ulasilamazsa EXE icindeki surum kullanilir.
$GUNCEL_YAMA = 'https://raw.githubusercontent.com/MertixtanStudios/open-mertixtan/main/mertixtan-exe/scripts/mertixtan.patch'

function Gerekli($komut, $wingetId, $ad) {
  if (Get-Command $komut -ErrorAction SilentlyContinue) { Yaz "  $ad kurulu." Green; return }
  if (-not (Get-Command winget -ErrorAction SilentlyContinue)) { throw "winget bulunamadi. $ad'i elle kurun, sonra tekrar deneyin." }
  Yaz "  $ad kuruluyor..." Yellow
  winget install --id $wingetId -e --silent --accept-package-agreements --accept-source-agreements
  YolTazele
  if (-not (Get-Command $komut -ErrorAction SilentlyContinue)) { throw "$ad kuruldu ama bulunamadi. Bilgisayari yeniden baslatip tekrar deneyin." }
}

# PowerShell 5.1: a native command's stderr, when redirected, becomes an error under 'Stop'.
function GitSessiz {
  $eski = $ErrorActionPreference; $ErrorActionPreference = 'Continue'
  try { & git @args 2>&1 | ForEach-Object { "$_" } } finally { $ErrorActionPreference = $eski }
}

Yaz '== Open Mertixtan: kurulum / guncelleme ==' Cyan
if (-not (Test-Path $YAMA)) { throw "mertixtan.patch bulunamadi: $YAMA" }

Yaz '[1/6] Gerekli araclar' Yellow
Gerekli 'git'  'Git.Git'           'Git'
Gerekli 'uv'   'astral-sh.uv'      'uv'
Gerekli 'node' 'OpenJS.NodeJS.LTS' 'Node.js'

Yaz '[2/6] Calisan Mertixtan kapatiliyor' Yellow
MertixtanDurdur

Yaz '[3/6] Kaynak kod' Yellow
if (-not (Test-Path (Join-Path $HEDEF '.git'))) {
  git clone $KAYNAK $HEDEF
  if ($LASTEXITCODE -ne 0) { throw 'Indirme (git clone) basarisiz.' }
}
git -C $HEDEF fetch --quiet origin
if ($LASTEXITCODE -ne 0) { throw 'git fetch basarisiz; internet baglantisini kontrol edin.' }
GitSessiz -C $HEDEF cat-file -e "$TABAN^{commit}" | Out-Null
if ($LASTEXITCODE -ne 0) { throw "Gerekli surum ($TABAN) bulunamadi." }
$kirli = GitSessiz -C $HEDEF status --porcelain --untracked-files=no
if ($kirli) {
  Yaz '  Klasorde degisiklik var; "mertixtan-yedek" adiyla saklaniyor (git stash list ile gorebilirsiniz).' DarkYellow
  GitSessiz -C $HEDEF stash push -m "mertixtan-yedek $(Get-Date -Format s)" | Out-Null
}
# Onceki bir Mertixtan kurulumunun ekledigi dosyalar (bizim dosyalarimiz) yamayla yeniden gelir.
foreach ($f in $YENI_DOSYALAR) {
  $yol = Join-Path $HEDEF $f
  if (Test-Path $yol) {
    GitSessiz -C $HEDEF ls-files --error-unmatch $f | Out-Null
    if ($LASTEXITCODE -ne 0) { Remove-Item $yol -Force }
  }
}
git -C $HEDEF checkout --quiet -B mertixtan $TABAN
if ($LASTEXITCODE -ne 0) { throw 'Surum degistirilemedi (git checkout).' }

Yaz '[4/6] Mertixtan degisiklikleri uygulaniyor' Yellow
$indirilen = Join-Path $env:TEMP 'mertixtan-guncel.patch'
try {
  [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
  Invoke-WebRequest -UseBasicParsing -Uri $GUNCEL_YAMA -OutFile $indirilen -TimeoutSec 60
  if ((Get-Item $indirilen).Length -gt 10000) {
    GitSessiz -C $HEDEF apply --cached --check --whitespace=nowarn $indirilen | Out-Null
    if ($LASTEXITCODE -eq 0) { $YAMA = $indirilen; Yaz '  GitHub''daki en yeni surum kullaniliyor.' Green }
    else { Yaz '  GitHub''daki surum uymadi; EXE icindeki surum kullaniliyor.' DarkYellow }
  }
} catch { Yaz '  GitHub''a ulasilamadi; EXE icindeki surum kullaniliyor.' DarkYellow }
# Yama git dizinine (index) uygulanir: Windows'taki CRLF satir sonlari sorun cikarmaz.
git -C $HEDEF apply --cached --check --whitespace=nowarn $YAMA
if ($LASTEXITCODE -ne 0) { throw 'Yama uygulanamiyor (git apply --check).' }
git -C $HEDEF apply --cached --whitespace=nowarn $YAMA
if ($LASTEXITCODE -ne 0) { throw 'Yama uygulanamadi.' }
git -C $HEDEF -c user.name=Mertixtan -c user.email=mertixtan@localhost commit --quiet --no-verify -m 'Open Mertixtan'
if ($LASTEXITCODE -ne 0) { throw 'Yama kaydedilemedi (git commit).' }
git -C $HEDEF checkout --quiet -- .
if ($LASTEXITCODE -ne 0) { throw 'Dosyalar guncellenemedi (git checkout).' }
Yaz '  Uygulandi.' Green

Yaz '[5/6] Python ve arayuz bagimliliklari (ilk kurulumda birkac dakika)' Yellow
Push-Location $HEDEF
try {
  uv sync --extra desktop --extra voice --extra ultron-desktop --extra browser
  if ($LASTEXITCODE -ne 0) { throw 'uv sync basarisiz.' }
  if (-not (Test-Path 'frontend\node_modules')) {
    Push-Location frontend
    npm install --no-audit --no-fund
    if ($LASTEXITCODE -ne 0) { npm install --no-audit --no-fund --engine-strict=false }
    $k = $LASTEXITCODE; Pop-Location
    if ($k -ne 0) { throw 'npm install basarisiz.' }
  }
} finally { Pop-Location }

Yaz '[6/6] Ayarlar ve kisayol' Yellow
$d = EnvOku
$ekle = @{ ULTRON_NAME = 'Mertixtan' }
if (-not $d.Contains('ULTRON_LANG')) {
  $ekle += @{ ULTRON_LANG = 'tr'; ULTRON_STT_LANG = 'tr'; ULTRON_DESKTOP_STT = 'small'; ULTRON_VOICE = 'tr-TR-AhmetNeural'; ULTRON_AUTO_PILOT = '1' }
}
EnvYaz $ekle
# MIMO yerel sunucu: eski kurulumlarin 8192'lik hafizasi Pilot icin kucuk; 32768'e cikar.
$mimoBat = Join-Path $MIMO 'baslat.bat'
if (Test-Path $mimoBat) {
  $icerik = Get-Content $mimoBat -Raw
  if ($icerik -match ' -c 8192 ') {
    Set-Content -Path $mimoBat -Value ($icerik -replace ' -c 8192 ', ' -c 32768 ') -Encoding ASCII -NoNewline
    Yaz '  MIMO hafizasi 32768''e cikarildi.' Green
    $calisan = @(Get-CimInstance Win32_Process -Filter "Name='llama-server.exe'" |
      Where-Object { $_.ExecutablePath -and $_.ExecutablePath.StartsWith($MIMO, [StringComparison]::OrdinalIgnoreCase) })
    if ($calisan.Count) {
      foreach ($p in $calisan) {
        Stop-Process -Id $p.ProcessId -Force -ErrorAction SilentlyContinue
        $ust = Get-CimInstance Win32_Process -Filter "ProcessId=$($p.ParentProcessId)" -ErrorAction SilentlyContinue
        if ($ust -and $ust.Name -eq 'cmd.exe') { Stop-Process -Id $ust.ProcessId -Force -ErrorAction SilentlyContinue }
      }
      Start-Sleep -Seconds 2
      Start-Process -FilePath $mimoBat -WorkingDirectory $MIMO -WindowStyle Minimized
      Yaz '  MIMO yeni ayarla yeniden baslatildi.' Green
    }
  }
}
try {
  $ws = New-Object -ComObject WScript.Shell
  $masa = [Environment]::GetFolderPath('Desktop')
  $exe = Join-Path $MX 'Mertixtan.exe'
  $lnk = $ws.CreateShortcut((Join-Path $masa 'Mertixtan.lnk'))
  $lnk.TargetPath = Join-Path $HEDEF '.venv\Scripts\pythonw.exe'
  $lnk.Arguments = '-m ultron.ultron_desktop --open'
  $lnk.WorkingDirectory = $HEDEF
  if (Test-Path $exe) { $lnk.IconLocation = "$exe,0" }
  $lnk.Description = 'Open Mertixtan'
  $lnk.Save()
  $eski = Join-Path $masa 'Ultron.lnk'
  if (Test-Path $eski) { Remove-Item $eski -Force }
} catch { Yaz '  Kisayol olusturulamadi (onemli degil).' DarkYellow }

Yaz ''
Yaz '== HAZIR ==' Green
Yaz 'Masaustunde "Mertixtan" kisayolu var. Model ve API anahtari icin Mertixtan.exe > "Model ve API anahtari".' Cyan
Yaz 'Ornek: "Mertixtan, Minecraft''i ac ve yeni bir dunya olustur."  Durdurmak: iki kez Esc ya da fareyi oynatin.'
if (-not $BaslatmaSorma) {
  $c = Read-Host 'Simdi baslatilsin mi? (E/H)'
  if ($c -match '^[eEyY]') { MertixtanBaslat }
}
