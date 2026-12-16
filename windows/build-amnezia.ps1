param(
    [string]$Go = 'go',
    [string]$Compiler = 'x86_64-w64-mingw32-gcc',
    [string]$Source = (Join-Path $PSScriptRoot 'build/awg-source')
)
$ErrorActionPreference = 'Stop'
$revision = 'e90531d15802cb976773f3b63443bc281f738ca3'
if (-not (Test-Path -LiteralPath $Source)) {
    git clone https://github.com/amnezia-vpn/amneziawg-windows.git $Source
    if ($LASTEXITCODE -ne 0) { throw 'Cannot fetch official AmneziaWG sources' }
}
$Source = (Resolve-Path -LiteralPath $Source).Path
git -C $Source checkout --detach $revision
if ($LASTEXITCODE -ne 0) { throw 'Cannot check out pinned AmneziaWG revision' }

# Use the official tunnel package, including its default-route socket binding
# and DNS configuration. The overlay only adds an in-memory config entry point.
$overlayDir = Join-Path $PSScriptRoot 'build/native-overlay'
New-Item -ItemType Directory -Force -Path $overlayDir | Out-Null
$original = Join-Path $Source 'tunnel/service.go'
$service = [IO.File]::ReadAllText($original).Replace("`r`n", "`n")
function Replace-RequiredText([string]$Text, [string]$Before, [string]$After) {
    if (-not $Text.Contains($Before)) { throw 'Pinned upstream source has changed' }
    return $Text.Replace($Before, $After)
}
$service = Replace-RequiredText $service "type tunnelService struct {`n`tPath string`n}" "type tunnelService struct {`n`tPath string`n`tConfigString string`n`tName string`n}"
$service = Replace-RequiredText $service 'config, err = conf.LoadFromPath(service.Path)' @'
if service.ConfigString != "" {
        config, err = conf.FromWgQuickWithUnknownEncoding(service.ConfigString, service.Name)
    } else {
        config, err = conf.LoadFromPath(service.Path)
    }
'@
$service = Replace-RequiredText $service @'
err = CopyConfigOwnerToIPCSecurityDescriptor(service.Path)
	if err != nil {
		serviceError = services.ErrorLoadConfiguration
		return
	}
'@ @'
if service.Path != "" {
        err = CopyConfigOwnerToIPCSecurityDescriptor(service.Path)
        if err != nil {
            serviceError = services.ErrorLoadConfiguration
            return
        }
    }
'@
$service = Replace-RequiredText $service '&tunnelService{confPath}' '&tunnelService{Path: confPath}'
$service += @'

// RunConfig is the Clienty You in-memory service entry point.
func RunConfig(config, name string) error {
    return svc.Run(name, &tunnelService{ConfigString: config, Name: name})
}
'@
$overlayService = Join-Path $overlayDir 'service.go'
[IO.File]::WriteAllText($overlayService, $service, [Text.UTF8Encoding]::new($false))
$overlay = Join-Path $overlayDir 'overlay.json'
@{ Replace = @{ $original = $overlayService } } | ConvertTo-Json -Depth 4 | ForEach-Object {
    [IO.File]::WriteAllText($overlay, $_, [Text.UTF8Encoding]::new($false))
}
$env:GOOS = 'windows'
$env:GOARCH = 'amd64'
$env:CGO_ENABLED = '1'
$env:CC = $Compiler
$env:CGO_CFLAGS = '-O3 -DWINVER=0x0601'
$dll = Join-Path $PSScriptRoot 'build/tunnel.dll'
$bridge = Join-Path $PSScriptRoot 'native/bridge.go'
Push-Location $Source
try {
    & $Go build -overlay $overlay -buildmode c-shared -ldflags '-w -s' -trimpath -o $dll $bridge
    if ($LASTEXITCODE -ne 0) { throw 'AmneziaWG build failed' }
} finally { Pop-Location }
Write-Output "Built $dll"
