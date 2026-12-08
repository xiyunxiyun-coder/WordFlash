$ErrorActionPreference = 'Continue'
$ProgressPreference = 'SilentlyContinue'
$root = Split-Path -Parent $PSScriptRoot      # WordFlash
$apk  = $PSScriptRoot                         # WordFlash\apk
$sdk  = Join-Path $root 'tools\android-sdk'
$bt   = Join-Path $sdk 'build-tools\35.0.0'
$plat = Join-Path $sdk 'platforms\android-34\android.jar'
$out  = Join-Path $apk 'build'
$errLog = Join-Path $apk 'build.log'
$assets = Join-Path $out 'assets'
$res  = Join-Path $out 'res'
$cls  = Join-Path $out 'classes'
$dex  = Join-Path $out 'dex'

Remove-Item $out -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $assets,$res,"$assets\mobile","$res\drawable",$cls,$dex | Out-Null

# 1. 网页 + 词库 + 图标
Copy-Item (Join-Path $root 'mobile\index.html') (Join-Path $assets 'mobile\index.html') -Force
Copy-Item (Join-Path $root 'res\icon.png') (Join-Path $res 'drawable\icon.png') -Force

$banks = @{}
Get-ChildItem (Join-Path $root '词库') -Filter *.txt | ForEach-Object {
    $banks[$_.Name] = [IO.File]::ReadAllText($_.FullName, [Text.Encoding]::UTF8)
}
$json = $banks | ConvertTo-Json -Compress
[IO.File]::WriteAllText((Join-Path $assets 'banks.js'), "window.WF_BANKS=$json;", (New-Object System.Text.UTF8Encoding($false)))

# 2. 编 Java
$srcs = Get-ChildItem (Join-Path $apk 'src') -Recurse -Filter *.java | ForEach-Object { $_.FullName }
& javac -encoding UTF-8 --release 11 -classpath $plat -d $cls $srcs 2> $errLog
if ($LASTEXITCODE -ne 0) { throw 'javac 失败' }

# 3. dex
$classFiles = Get-ChildItem $cls -Recurse -Filter *.class | ForEach-Object { $_.FullName }
& (Join-Path $bt 'd8.bat') --lib $plat --min-api 24 --output $dex $classFiles 2> $errLog
if ($LASTEXITCODE -ne 0) { throw 'd8 失败' }

# 4. 资源 + 清单
& (Join-Path $bt 'aapt2.exe') compile --dir $res -o (Join-Path $out 'res.zip') 2> $errLog
if ($LASTEXITCODE -ne 0) { throw 'aapt2 compile 失败' }
& (Join-Path $bt 'aapt2.exe') link -o (Join-Path $out 'base.apk') -I $plat `
    --manifest (Join-Path $apk 'AndroidManifest.xml') `
    -R (Join-Path $out 'res.zip') --auto-add-overlay 2> $errLog
if ($LASTEXITCODE -ne 0) { throw 'aapt2 link 失败' }

# 5. 塞 classes.dex
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [IO.Compression.ZipFile]::Open((Join-Path $out 'base.apk'), 'Update')
[IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, (Join-Path $dex 'classes.dex'), 'classes.dex') | Out-Null
[IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, (Join-Path $assets 'mobile\index.html'), 'assets/mobile/index.html') | Out-Null
[IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, (Join-Path $assets 'banks.js'), 'assets/banks.js') | Out-Null
$zip.Dispose()

# 6. 对齐 + 签名
& (Join-Path $bt 'zipalign.exe') -f 4 (Join-Path $out 'base.apk') (Join-Path $out 'aligned.apk') 2> $errLog
$ks = Join-Path $apk 'debug.keystore'
if (-not (Test-Path $ks)) {
    & keytool -genkeypair -keystore $ks -alias androiddebugkey -storepass android -keypass android `
        -dname 'CN=Android Debug,O=Android,C=US' -keyalg RSA -validity 10000 2> $errLog
}
$signed = Join-Path $out 'signed.apk'
& (Join-Path $bt 'apksigner.bat') sign --ks $ks --ks-pass pass:android --key-pass pass:android `
    --out $signed (Join-Path $out 'aligned.apk') 2> $errLog
if (-not (Test-Path $signed)) { throw 'apksigner 失败' }
$final = Join-Path $root 'dist\汐匀背单词.apk'
Copy-Item $signed $final -Force
if ($LASTEXITCODE -ne 0) { throw 'apksigner 失败' }

Get-Item $final | Select-Object FullName, @{n='MB'; e={[math]::Round($_.Length/1MB,2)}}
