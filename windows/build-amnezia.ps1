param([string]$Go = 'go', [string]$Compiler = 'x86_64-w64-mingw32-gcc')
$ErrorActionPreference = 'Stop'
$source = Join-Path $PSScriptRoot 'build/awg-source'
$revision = 'e90531d15802cb976773f3b63443bc281f738ca3'
if (-not (Test-Path -LiteralPath $source)) {
    git clone https://github.com/amnezia-vpn/amneziawg-windows.git $source
    if ($LASTEXITCODE -ne 0) { throw 'Cannot fetch official AmneziaWG sources' }
}
git -C $source checkout --detach $revision
if ($LASTEXITCODE -ne 0) { throw 'Cannot check out pinned AmneziaWG revision' }
$env:GOOS = 'windows'
$env:GOARCH = 'amd64'
$env:CGO_ENABLED = '1'
$env:CC = $Compiler
$env:CGO_CFLAGS = '-O3 -DWINVER=0x0601'
$dll = Join-Path $PSScriptRoot 'build/tunnel.dll'
Push-Location $source
try {
    & $Go build -buildmode c-shared -ldflags '-w -s' -trimpath -o $dll
    if ($LASTEXITCODE -ne 0) { throw 'AmneziaWG build failed' }
} finally { Pop-Location }
Write-Output "Built $dll"
