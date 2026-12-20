<#
  Publica una version nueva de ChargeLink (celular + PC) en GitHub Releases.
  La app Android y ChargeLink Desktop buscan actualizaciones ahi.

  Antes de ejecutarlo:
    1. Sube versionCode y versionName en app/build.gradle.kts.
    2. Pon el mismo numero en APP_VERSION de pc/chargelink_desktop.py.
    3. Configura chargelink.updateRepo=owner/repo en gradle.properties.
    4. Ten instalados y con sesion iniciada: gh (gh auth login) y pyinstaller.

  Uso:
    .\scripts\publicar_version.ps1                 # notas generadas por GitHub
    .\scripts\publicar_version.ps1 -Notas "Arreglos y mejoras"
#>
param(
    [string]$Notas = ""
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

# --- Versiones ------------------------------------------------------------
$gradle = Get-Content "app/build.gradle.kts" -Raw
$androidVersion = [regex]::Match($gradle, 'versionName\s*=\s*"([^"]+)"').Groups[1].Value
$py = Get-Content "pc/chargelink_desktop.py" -Raw
$pcVersion = [regex]::Match($py, 'APP_VERSION\s*=\s*"([^"]+)"').Groups[1].Value
if (-not $androidVersion -or $androidVersion -ne $pcVersion) {
    throw "Las versiones no coinciden: Android '$androidVersion' / PC '$pcVersion'. Iguala versionName y APP_VERSION."
}

$props = Get-Content "gradle.properties" | Where-Object { $_ -match '^chargelink\.updateRepo=' }
$repo = ($props -replace '^chargelink\.updateRepo=', '').Trim()
if (-not $repo) { throw "Configura chargelink.updateRepo=owner/repo en gradle.properties." }

$tag = "v$androidVersion"
Write-Host "Publicando ChargeLink $tag en $repo" -ForegroundColor Cyan

# --- APK firmado ------------------------------------------------------------
if (-not (Test-Path "keystore.properties")) {
    throw "Falta keystore.properties: el APK quedaria firmado con la clave de depuracion y no actualizaria la app instalada."
}
& .\gradlew.bat :app:assembleRelease --console=plain
if ($LASTEXITCODE -ne 0) { throw "Fallo la compilacion del APK." }
New-Item -ItemType Directory -Force "dist" | Out-Null
$apk = Join-Path $root "dist/ChargeLink-$androidVersion.apk"
Copy-Item "app/build/outputs/apk/release/app-release.apk" $apk -Force

# --- EXE de la PC -------------------------------------------------------------
$pcDir = Join-Path $root "pc"
$work = Join-Path $root "build/pyinstaller"
& pyinstaller --noconfirm --onefile --windowed `
    --name ChargeLinkDesktop `
    --icon (Join-Path $pcDir "chargelink_icon.ico") `
    --distpath $work --workpath $work --specpath $work `
    (Join-Path $pcDir "chargelink_desktop.py")
if ($LASTEXITCODE -ne 0) { throw "Fallo la compilacion de ChargeLinkDesktop.exe." }
$exe = Join-Path $work "ChargeLinkDesktop.exe"

# --- Release ------------------------------------------------------------------
$ghArgs = @("release", "create", $tag, $apk, $exe, "--repo", $repo, "--title", "ChargeLink $androidVersion")
if ($Notas) { $ghArgs += @("--notes", $Notas) } else { $ghArgs += "--generate-notes" }
& gh @ghArgs
if ($LASTEXITCODE -ne 0) { throw "No se pudo crear la release en GitHub." }

Write-Host "Listo: la app del celular y la de PC veran la version $androidVersion." -ForegroundColor Green
