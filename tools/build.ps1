# BigChat (大字聊天) APK 手动构建脚本（无需 Gradle / Android Studio）
#
# 环境要求：
#   JDK 8+            通过 JDK_HOME / JAVA_HOME 环境变量，或 PATH 中的 javac 自动定位
#   Android SDK       通过 ANDROID_HOME / ANDROID_SDK_ROOT 环境变量，或默认 %LOCALAPPDATA%\Android\Sdk
#                     需包含 build-tools（34.0.0+）与 platforms\android-34
#
# 用法：
#   powershell -NoProfile -File tools\build.ps1
#
# 流水线：aapt2 compile/link -> javac -> d8 -> jar 合入 dex -> zipalign -> apksigner
# 产物：apk\BigChat.apk（debug 密钥签名）

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot

function Resolve-Jdk {
    foreach ($v in @("JDK_HOME", "JAVA_HOME")) {
        $p = [System.Environment]::GetEnvironmentVariable($v)
        if ($p -and (Test-Path (Join-Path $p "bin\javac.exe"))) { return $p }
    }
    $cmd = Get-Command javac.exe -ErrorAction SilentlyContinue
    if ($cmd) { return Split-Path (Split-Path $cmd.Source -Parent) -Parent }
    throw "JDK not found. Set JDK_HOME / JAVA_HOME, or put javac on PATH."
}

function Resolve-Sdk {
    foreach ($v in @("ANDROID_HOME", "ANDROID_SDK_ROOT")) {
        $p = [System.Environment]::GetEnvironmentVariable($v)
        if ($p -and (Test-Path (Join-Path $p "build-tools"))) { return $p }
    }
    $def = Join-Path $env:LOCALAPPDATA "Android\Sdk"
    if (Test-Path (Join-Path $def "build-tools")) { return $def }
    throw "Android SDK not found. Set ANDROID_HOME / ANDROID_SDK_ROOT (must contain build-tools + platforms\android-34)."
}

$jdk = Resolve-Jdk
$sdk = Resolve-Sdk

# 取最新 build-tools；platform 优先 android-34
$bt = (Get-ChildItem (Join-Path $sdk "build-tools") -Directory |
        Sort-Object Name | Select-Object -Last 1).FullName
if (Test-Path (Join-Path $sdk "platforms\android-34\android.jar")) {
    $jar = Join-Path $sdk "platforms\android-34\android.jar"
} else {
    $plat = (Get-ChildItem (Join-Path $sdk "platforms") -Directory |
             Sort-Object Name | Select-Object -Last 1).FullName
    $jar = Join-Path $plat "android.jar"
}

$build = Join-Path $root "build"
$apkDir = Join-Path $root "apk"

Remove-Item $build -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Path "$build\classes", "$build\dex", "$build\resflat" -Force | Out-Null
New-Item -ItemType Directory -Path $apkDir -Force | Out-Null

Write-Host "== 1/6 javac =="
& "$jdk\bin\javac.exe" -encoding UTF-8 -source 8 -target 8 -classpath $jar `
    -d "$build\classes" "$root\src\com\example\bigchat\MainActivity.java"
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

Write-Host "== 2/6 aapt2 compile (res) =="
& "$bt\aapt2.exe" compile --dir "$root\res" -o "$build\resflat"
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }

Write-Host "== 3/6 aapt2 link =="
$flats = @(Get-ChildItem "$build\resflat\*.flat" | ForEach-Object { $_.FullName })
if ($flats.Count -eq 0) { throw "no compiled resources found" }
& "$bt\aapt2.exe" link -o "$build\app-unsigned.apk" -I $jar --manifest "$root\AndroidManifest.xml" @flats
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

Write-Host "== 4/6 d8 =="
$classes = @(Get-ChildItem "$build\classes" -Recurse -Filter *.class | ForEach-Object { $_.FullName })
& "$bt\d8.bat" --release --lib $jar --min-api 24 --output "$build\dex" @classes
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Write-Host "== 5/6 pack + zipalign =="
Push-Location "$build\dex"
& "$jdk\bin\jar.exe" uf "$build\app-unsigned.apk" classes.dex
Pop-Location
if ($LASTEXITCODE -ne 0) { throw "jar failed" }
& "$bt\zipalign.exe" -f 4 "$build\app-unsigned.apk" "$build\app-aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }

Write-Host "== 6/6 sign =="
$ks = Join-Path $root "debug.keystore"
if (-not (Test-Path $ks)) {
    & "$jdk\bin\keytool.exe" -genkeypair -v -keystore $ks -alias androiddebugkey `
        -keypass android -storepass android -keyalg RSA -keysize 2048 -validity 10000 `
        -dname "CN=Android Debug,O=Android,C=US"
    if ($LASTEXITCODE -ne 0) { throw "keytool failed" }
}
& "$bt\apksigner.bat" sign --ks $ks --ks-pass pass:android --key-pass pass:android `
    --ks-key-alias androiddebugkey "$build\app-aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "apksigner failed" }

$out = Join-Path $apkDir "BigChat.apk"
Copy-Item "$build\app-aligned.apk" $out -Force
Write-Host "== verify =="
& "$bt\apksigner.bat" verify $out
if ($LASTEXITCODE -ne 0) { throw "verify failed" }
Write-Host "DONE -> $out"