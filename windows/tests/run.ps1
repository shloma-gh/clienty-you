param([string]$AmneziaDll)
$ErrorActionPreference = 'Stop'
$windowsDir = Split-Path $PSScriptRoot -Parent
$root = Split-Path $windowsDir -Parent
$output = Join-Path $windowsDir 'build/IntegrationTests.exe'
New-Item -ItemType Directory -Force -Path (Split-Path $output -Parent) | Out-Null
$sources = @('Models.cs','UriAndSubscription.cs','DeviceIdentity.cs','AmneziaConfigParser.cs','DiagnosticLog.cs') | ForEach-Object { Join-Path $windowsDir "src/$_" }
$sources += Join-Path $PSScriptRoot 'IntegrationTests.cs'
& (Join-Path $env:WINDIR 'Microsoft.NET/Framework64/v4.0.30319/csc.exe') /nologo /target:exe /platform:x64 "/out:$output" /r:System.Net.Http.dll /r:System.Web.Extensions.dll @sources
if ($LASTEXITCODE -ne 0) { throw 'Test compilation failed' }
if ($AmneziaDll) { & $output (Join-Path $root 'tests/fixtures/amnezia.vpn') $AmneziaDll }
else { & $output (Join-Path $root 'tests/fixtures/amnezia.vpn') }
if ($LASTEXITCODE -ne 0) { throw 'Integration tests failed' }
