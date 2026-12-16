param([string]$AmneziaDll)
$ErrorActionPreference = 'Stop'
$windowsDir = Split-Path $PSScriptRoot -Parent
$root = Split-Path $windowsDir -Parent
$output = Join-Path $windowsDir 'build/IntegrationTests.exe'
New-Item -ItemType Directory -Force -Path (Split-Path $output -Parent) | Out-Null
$sources = @('Models.cs','UriAndSubscription.cs','DeviceIdentity.cs','AmneziaConfigParser.cs','DiagnosticLog.cs','AppUpdater.cs','RoutingLists.cs') | ForEach-Object { Join-Path $windowsDir "src/$_" }
$sources += Join-Path $PSScriptRoot 'IntegrationTests.cs'
$sources += Join-Path $PSScriptRoot 'UpdaterTestStubs.cs'
& (Join-Path $env:WINDIR 'Microsoft.NET/Framework64/v4.0.30319/csc.exe') /nologo /target:exe /platform:x64 "/out:$output" /r:System.Net.Http.dll /r:System.Web.Extensions.dll @sources
if ($LASTEXITCODE -ne 0) { throw 'Test compilation failed' }
if ($AmneziaDll) { & $output (Join-Path $root 'tests/fixtures/amnezia.vpn') $AmneziaDll }
else { & $output (Join-Path $root 'tests/fixtures/amnezia.vpn') }
if ($LASTEXITCODE -ne 0) { throw 'Integration tests failed' }

# Exercise replacement and restart using disposable test executables.
$harness = Join-Path $windowsDir 'build/UpdateHarness.exe'
$updaterSources = @('AppUpdater.cs','DiagnosticLog.cs') | ForEach-Object { Join-Path $windowsDir "src/$_" }
& (Join-Path $env:WINDIR 'Microsoft.NET/Framework64/v4.0.30319/csc.exe') /nologo /target:winexe /platform:x64 "/out:$harness" /r:System.Net.Http.dll /r:System.Web.Extensions.dll @updaterSources (Join-Path $PSScriptRoot 'UpdaterTestStubs.cs') (Join-Path $PSScriptRoot 'UpdateHarness.cs')
if ($LASTEXITCODE -ne 0) { throw 'Update harness compilation failed' }
$testDir = Join-Path (Join-Path $windowsDir 'build') ('update-test-' + [Guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $testDir | Out-Null
$source = Join-Path $testDir 'source.exe'
$target = Join-Path $testDir 'target.exe'
$marker = Join-Path $testDir 'started.txt'
try {
    Copy-Item -LiteralPath $harness -Destination $source
    [IO.File]::WriteAllText($target, 'old test file')
    $hash = (Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash.ToLowerInvariant()
    $env:CLIENTY_UPDATE_TEST_MARKER = $marker
    $process = Start-Process -FilePath $source -ArgumentList @('--apply-update','2147483647',('"' + $target + '"'),$hash) -WindowStyle Hidden -PassThru
    if (-not $process.WaitForExit(30000)) { throw 'Update harness timed out' }
    for ($i = 0; $i -lt 100 -and -not (Test-Path -LiteralPath $marker); $i++) { Start-Sleep -Milliseconds 100 }
    if (-not (Test-Path -LiteralPath $marker) -or (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash.ToLowerInvariant() -ne $hash) { throw 'Update replacement or restart failed' }
    Write-Output 'PASS: update replacement and restart'
} finally {
    Remove-Item Env:CLIENTY_UPDATE_TEST_MARKER -ErrorAction SilentlyContinue
    $resolved = (Resolve-Path -LiteralPath $testDir).Path
    $buildRoot = (Resolve-Path -LiteralPath (Join-Path $windowsDir 'build')).Path
    if ((Split-Path $resolved -Parent) -eq $buildRoot -and (Split-Path $resolved -Leaf) -like 'update-test-*') {
        Get-ChildItem -LiteralPath $resolved -File | Remove-Item -Force
        [IO.Directory]::Delete($resolved, $false)
    }
}
