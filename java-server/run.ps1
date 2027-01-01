$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$repo = Split-Path -Parent $root

if (-not (Test-Path (Join-Path $root 'build/classes'))) {
    & (Join-Path $root 'build.ps1')
}

Push-Location $repo
try {
    & java -cp (Join-Path $root 'build/classes') io.nostalgiacore.Bootstrap --properties (Join-Path $root 'server.properties') @args
} finally {
    Pop-Location
}
