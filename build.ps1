# CarDesk 一鍵編譯腳本（不需要 Gradle / Android Studio 工程）
# 用法： powershell -ExecutionPolicy Bypass -File build.ps1
$ErrorActionPreference = 'Stop'

$root      = Split-Path -Parent $MyInvocation.MyCommand.Path
$sdk       = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$bt        = Join-Path $sdk 'build-tools\36.0.0'
$androidJar= Join-Path $sdk 'platforms\android-36\android.jar'
$jdk       = 'C:\Program Files\Android\Android Studio\jbr'
$app       = Join-Path $root 'app\src\main'
$build     = Join-Path $root 'build'
$gen       = Join-Path $build 'gen'
$classes   = Join-Path $build 'classes'
$dex       = Join-Path $build 'dex'

foreach ($p in @($bt, $androidJar, (Join-Path $jdk 'bin\javac.exe'))) {
    if (-not (Test-Path $p)) { throw "找不到必要路徑：$p" }
}

if (Test-Path $build) { Remove-Item $build -Recurse -Force }
New-Item -ItemType Directory -Path $gen, $classes, $dex -Force | Out-Null

# d8 / apksigner 需要 JDK
$env:JAVA_HOME = $jdk
$env:PATH = (Join-Path $jdk 'bin') + ';' + $env:PATH

$aapt2    = Join-Path $bt 'aapt2.exe'
$zipalign = Join-Path $bt 'zipalign.exe'
$apksigner= Join-Path $bt 'apksigner.bat'
$javac    = Join-Path $jdk 'bin\javac.exe'
$keytool  = Join-Path $jdk 'bin\keytool.exe'

# 1. 編譯資源
Write-Host '[1/6] aapt2 compile' -ForegroundColor Cyan
& $aapt2 compile --dir (Join-Path $app 'res') -o (Join-Path $build 'res.zip')

# 2. 連結資源 + 產生 R.java
Write-Host '[2/6] aapt2 link' -ForegroundColor Cyan
$unsigned = Join-Path $build 'unsigned.apk'
& $aapt2 link -o $unsigned -I $androidJar --manifest (Join-Path $app 'AndroidManifest.xml') `
    --java $gen --min-sdk-version 23 --target-sdk-version 36 --auto-add-overlay (Join-Path $build 'res.zip')

# 3. 編譯 Java
Write-Host '[3/6] javac' -ForegroundColor Cyan
$sources = @(Get-ChildItem -Path (Join-Path $app 'java'), $gen -Recurse -Filter *.java | ForEach-Object { $_.FullName })
& $javac -encoding UTF-8 --release 8 -nowarn -classpath $androidJar -d $classes $sources
if ($LASTEXITCODE -ne 0) { throw 'javac 失敗' }

# 4. dex
Write-Host '[4/6] d8' -ForegroundColor Cyan
$classFiles = @(Get-ChildItem -Path $classes -Recurse -Filter *.class | ForEach-Object { $_.FullName })
& (Join-Path $bt 'd8.bat') --min-api 23 --lib $androidJar --output $dex $classFiles
if ($LASTEXITCODE -ne 0) { throw 'd8 失敗' }

# 5. 把 classes.dex 塞進 APK
Write-Host '[5/6] 打包 dex' -ForegroundColor Cyan
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open($unsigned, 'Update')
$entry = $zip.CreateEntry('classes.dex', [System.IO.Compression.CompressionLevel]::Optimal)
$es = $entry.Open()
$fs = [System.IO.File]::OpenRead((Join-Path $dex 'classes.dex'))
$fs.CopyTo($es); $fs.Close(); $es.Close(); $zip.Dispose()

$aligned = Join-Path $build 'aligned.apk'
& $zipalign -p -f 4 $unsigned $aligned
if ($LASTEXITCODE -ne 0) { throw 'zipalign 失敗' }

# 6. 簽名
Write-Host '[6/6] apksigner' -ForegroundColor Cyan
$ks = Join-Path $root 'cardesk.jks'
if (-not (Test-Path $ks)) {
    $old = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    & $keytool -genkeypair -keystore $ks -alias cardesk -keyalg RSA -keysize 2048 -validity 10950 `
        -storepass cardesk123 -keypass cardesk123 -dname 'CN=CarDesk,O=Seanlan,C=TW' 2>&1 | Out-Null
    $ErrorActionPreference = $old
}
$out = Join-Path $root 'CarDesk.apk'
$old2 = $ErrorActionPreference
$ErrorActionPreference = 'Continue'
& $apksigner sign --ks $ks --ks-key-alias cardesk --ks-pass pass:cardesk123 `
    --key-pass pass:cardesk123 --min-sdk-version 23 `
    --v1-signing-enabled true --v2-signing-enabled true `
    --out $out $aligned 2>&1 | Out-Null
$ErrorActionPreference = $old2
if (-not (Test-Path $out)) { throw 'apksigner 失敗' }

Write-Host ''
Write-Host "完成： $out" -ForegroundColor Green
Get-Item $out | Select-Object Name, @{n='MB';e={[math]::Round($_.Length/1MB,2)}}
