param([Parameter(Mandatory=$true)][string]$AmneziaDll)
$ErrorActionPreference = 'Stop'
$buildDir = Join-Path $PSScriptRoot 'build'
New-Item -ItemType Directory -Force -Path $buildDir | Out-Null
function Get-Archive([string]$Name, [string]$Url, [string]$Sha) {
    $archive = Join-Path $buildDir $Name
    if (-not (Test-Path -LiteralPath $archive)) { Invoke-WebRequest -Uri $Url -OutFile $archive }
    if ((Get-FileHash -LiteralPath $archive -Algorithm SHA256).Hash -ne $Sha) { throw "Checksum mismatch: $Name" }
    $unpacked = Join-Path $buildDir ($Name + '.unpacked')
    if (-not (Test-Path -LiteralPath $unpacked)) { Expand-Archive -LiteralPath $archive -DestinationPath $unpacked }
    return $unpacked
}
$singBox = Get-Archive 'sing-box.zip' 'https://github.com/SagerNet/sing-box/releases/download/v1.14.8/sing-box-1.14.8-windows-amd64.zip' '2d92eebbfe43cba7830eabac506309a97bf7ba6b2e8ba54543dc49baf3fb84f6'
$wintun = Get-Archive 'wintun.zip' 'https://www.wintun.net/builds/wintun-0.14.1.zip' '07c256185d6ee3652e09fa55c0b673e2624b565e02c4b9091c79ca7d2f24ef51'
$files = @{
    'sing-box.exe' = (Get-ChildItem -LiteralPath $singBox -Filter 'sing-box.exe' -Recurse | Select-Object -First 1).FullName
    'wintun.dll' = Join-Path $wintun 'wintun/bin/amd64/wintun.dll'
    'tunnel.dll' = (Resolve-Path -LiteralPath $AmneziaDll).Path
}
$resources = @()
$geo = Join-Path $PSScriptRoot 'resources/geoip-ru.srs'
if ((Get-FileHash -LiteralPath $geo -Algorithm SHA256).Hash -ne '77BC1D9328AF24E5E79CAC3E0C6E6964695A7049C4D65E4BEEA858F0845595EB') { throw 'GeoIP checksum mismatch' }
$resources += "/resource:$geo,geoip-ru.srs"
foreach ($name in $files.Keys) {
    $gzip = Join-Path $buildDir ($name + '.gz')
    $input = [IO.File]::OpenRead($files[$name])
    $output = [IO.File]::Create($gzip)
    $compress = [IO.Compression.GZipStream]::new($output, [IO.Compression.CompressionLevel]::Optimal)
    try { $input.CopyTo($compress) } finally { $compress.Dispose(); $output.Dispose(); $input.Dispose() }
    $resources += "/resource:$gzip,$name.gz"
}
$framework = Join-Path $env:WINDIR 'Microsoft.NET/Framework64/v4.0.30319'
$csc = Join-Path $framework 'csc.exe'
$references = @('System.Net.Http.dll','System.Web.Extensions.dll','System.ServiceProcess.dll','System.Windows.Forms.dll','System.Xaml.dll') | ForEach-Object { "/r:$_" }
$references += @('WindowsBase.dll','PresentationCore.dll','PresentationFramework.dll') | ForEach-Object { '/r:' + (Join-Path $framework "WPF/$_") }
$sources = Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'src') -Filter '*.cs' | ForEach-Object FullName
$exe = Join-Path $buildDir 'ClientyYou.exe'
& $csc /nologo /target:winexe /platform:x64 /optimize+ "/out:$exe" @references @resources @sources
if ($LASTEXITCODE -ne 0) { throw 'Windows compilation failed' }
Write-Output "Built $exe"
