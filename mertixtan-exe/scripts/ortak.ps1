# Open Mertixtan - ortak yardimcilar (kur.ps1, ayarlar.ps1, mimo.ps1 bunu kullanir)
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

$script:HEDEF    = Join-Path $env:USERPROFILE 'OpenUltron'
$script:AYAR     = Join-Path $env:USERPROFILE '.openjarvis'
$script:ENVDOSYA = Join-Path $script:AYAR 'cloud-keys.env'
$script:MX       = Join-Path $env:LOCALAPPDATA 'Mertixtan'
$script:MIMO     = Join-Path $env:LOCALAPPDATA 'MIMO-Yerel'
# MIMO yerel sunucu anahtari: bu bilgisayara ozel. Var olan kurulumun anahtari korunur
# (baslat.bat icindeki --api-key), yoksa rastgele uretilip MIMO klasorune kaydedilir.
function MimoAnahtari {
  $dosya = Join-Path $script:MIMO 'anahtar.txt'
  if (Test-Path $dosya) { $k = (Get-Content $dosya -Raw).Trim(); if ($k) { return $k } }
  $bat = Join-Path $script:MIMO 'baslat.bat'
  $k = $null
  if (Test-Path $bat) {
    $m = [regex]::Match((Get-Content $bat -Raw), '--api-key\s+(\S+)')
    if ($m.Success) { $k = $m.Groups[1].Value }
  }
  if (-not $k) {
    $b = New-Object byte[] 24; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b)
    $k = 'mimo-' + (($b | ForEach-Object { $_.ToString('x2') }) -join '')
  }
  New-Item -ItemType Directory -Force -Path $script:MIMO | Out-Null
  Set-Content -Path $dosya -Value $k -Encoding ASCII
  return $k
}
$script:MIMO_ANAHTAR = MimoAnahtari
$script:MIMO_PORT = 8090

function Yaz($m, $renk = 'Gray') { Write-Host $m -ForegroundColor $renk }
function YolTazele { $env:Path = [Environment]::GetEnvironmentVariable('Path', 'Machine') + ';' + [Environment]::GetEnvironmentVariable('Path', 'User') }

# cloud-keys.env: KEY=VALUE satirlari. Okurken yorumlari ve sirayi korur.
function EnvOku {
  $d = [ordered]@{}
  if (Test-Path $script:ENVDOSYA) {
    foreach ($s in [IO.File]::ReadAllLines($script:ENVDOSYA)) {
      $t = $s.Trim().TrimStart([char]0xFEFF)
      if ($t -and -not $t.StartsWith('#') -and $t.Contains('=')) {
        $i = $t.IndexOf('='); $d[$t.Substring(0, $i).Trim()] = $t.Substring($i + 1).Trim()
      }
    }
  }
  return $d
}

# Degisiklikleri yazar: $ayarla = @{AD='deger'}, $sil = @('AD').
# Once yedek alir (cloud-keys.env.yedek). BOM'suz UTF-8 yazar (Python bunu bekliyor).
function EnvYaz([hashtable]$ayarla, [string[]]$sil = @()) {
  New-Item -ItemType Directory -Force -Path $script:AYAR | Out-Null
  $satirlar = New-Object System.Collections.Generic.List[string]
  $kalan = @{} + $ayarla
  if (Test-Path $script:ENVDOSYA) {
    Copy-Item $script:ENVDOSYA "$($script:ENVDOSYA).yedek" -Force
    foreach ($s in [IO.File]::ReadAllLines($script:ENVDOSYA)) {
      $t = $s.Trim().TrimStart([char]0xFEFF)
      if ($t -and -not $t.StartsWith('#') -and $t.Contains('=')) {
        $ad = $t.Substring(0, $t.IndexOf('=')).Trim()
        if ($sil -contains $ad) { continue }
        if ($kalan.ContainsKey($ad)) { $satirlar.Add("$ad=$($kalan[$ad])"); $kalan.Remove($ad); continue }
      }
      $satirlar.Add($s.TrimStart([char]0xFEFF))
    }
  }
  foreach ($ad in $kalan.Keys) { $satirlar.Add("$ad=$($kalan[$ad])") }
  [IO.File]::WriteAllLines($script:ENVDOSYA, $satirlar, (New-Object Text.UTF8Encoding($false)))
}

# Calisan Mertixtan/Ultron'u kapatir (yalnizca OpenUltron klasorundeki surecler).
function MertixtanDurdur {
  $kok = $script:HEDEF
  Get-CimInstance Win32_Process | Where-Object {
    ($_.ExecutablePath -and $_.ExecutablePath.StartsWith($kok, [StringComparison]::OrdinalIgnoreCase)) -or
    ($_.Name -eq 'node.exe' -and $_.CommandLine -and $_.CommandLine.IndexOf($kok, [StringComparison]::OrdinalIgnoreCase) -ge 0)
  } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
  Start-Sleep -Seconds 2
}

function MertixtanBaslat {
  $py = Join-Path $script:HEDEF '.venv\Scripts\pythonw.exe'
  if (-not (Test-Path $py)) { throw 'Mertixtan kurulu degil. Once "Kur / Guncelle" ile kurun.' }
  Start-Process -FilePath $py -ArgumentList '-m', 'ultron.ultron_desktop', '--open' -WorkingDirectory $script:HEDEF
}
