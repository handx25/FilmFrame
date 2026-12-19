param(
    [Parameter(Mandatory=$true)][string]$AndroidJar,
    [Parameter(Mandatory=$true)][string]$BuildTools,
    [string]$JavaHome = $env:JAVA_HOME,
    [string]$CompilerHome = $JavaHome,
    [string]$ResourceTools = $BuildTools
)
$ErrorActionPreference = 'Stop'
$projectRoot = $PSScriptRoot
$AndroidJar = (Resolve-Path -LiteralPath $AndroidJar).Path
$BuildTools = (Resolve-Path -LiteralPath $BuildTools).Path
$ResourceTools = (Resolve-Path -LiteralPath $ResourceTools).Path
$buildFolder = Join-Path $projectRoot 'build'
New-Item -ItemType Directory -Force $buildFolder,"$buildFolder/classes-1112","$buildFolder/dex","$projectRoot/signing" | Out-Null
function Check([string]$step) { if ($LASTEXITCODE -ne 0) { throw "$step failed ($LASTEXITCODE)" } }
& "$ResourceTools/aapt2.exe" compile --dir "$projectRoot/res" -o "$buildFolder/resources.zip"
Check 'Resource compilation'
& "$ResourceTools/aapt2.exe" link -I $AndroidJar --manifest "$projectRoot/AndroidManifest.xml" -o "$buildFolder/unsigned.apk" "$buildFolder/resources.zip"
Check 'Resource linking'
$sourceFiles = @(Get-ChildItem -LiteralPath "$projectRoot/src" -Recurse -Filter '*.java' | ForEach-Object { $_.FullName })
& "$CompilerHome/bin/javac.exe" -encoding UTF-8 -source 8 -target 8 -classpath $AndroidJar -d "$buildFolder/classes-1112" @sourceFiles
Check 'Java compilation'
& "$JavaHome/bin/jar.exe" cf "$buildFolder/classes.jar" -C "$buildFolder/classes-1112" .
Check 'Class packaging'
& "$JavaHome/bin/java.exe" -cp "$BuildTools/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 26 --lib $AndroidJar --output "$buildFolder/dex" "$buildFolder/classes.jar"
Check 'DEX compilation'
# jar writes '/' separators for nested assets on Windows. Direct aapt2 -A used
# backslashes in ZIP names, which prevents Android AssetManager opening fonts.
& "$JavaHome/bin/jar.exe" uf "$buildFolder/unsigned.apk" -C "$buildFolder/dex" classes.dex -C "$projectRoot" assets
Check 'DEX packaging'
& "$BuildTools/zipalign.exe" -f 4 "$buildFolder/unsigned.apk" "$buildFolder/aligned.apk"
Check 'ZIP alignment'
$signingFile = "$projectRoot/signing/whiteframe.jks"
# Keep this private key for compatible future updates. It is excluded from the source ZIP.
if (!(Test-Path -LiteralPath $signingFile)) {
    & "$JavaHome/bin/keytool.exe" -genkeypair -keystore $signingFile -storepass whiteframe-local -keypass whiteframe-local -alias whiteframe -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=WhiteFrame, O=WhiteFrame, C=CN' -noprompt
    Check 'Signing key generation'
}
& "$JavaHome/bin/java.exe" -jar "$BuildTools/lib/apksigner.jar" sign --ks $signingFile --ks-key-alias whiteframe --ks-pass pass:whiteframe-local --key-pass pass:whiteframe-local --out "$buildFolder/FilmFrame-1.11.2.apk" "$buildFolder/aligned.apk"
Check 'APK signing'
& "$JavaHome/bin/java.exe" -jar "$BuildTools/lib/apksigner.jar" verify --verbose "$buildFolder/FilmFrame-1.11.2.apk"
Check 'APK verification'
Write-Output "Built: $buildFolder/FilmFrame-1.11.2.apk"
