$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$src  = Join-Path $root 'src/main/java'
$res  = Join-Path $root 'src/main/resources'
$out  = Join-Path $root 'build/classes'

if (Test-Path $out) { Remove-Item $out -Recurse -Force }
New-Item -ItemType Directory -Path $out -Force | Out-Null

$files = Get-ChildItem $src -Recurse -Filter *.java | ForEach-Object { $_.FullName }
if ($files.Count -eq 0) { throw "No Java sources found in $src" }

& javac --release 17 -encoding UTF-8 -d $out $files
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

if (Test-Path $res) {
    Get-ChildItem $res -Recurse -File | ForEach-Object {
        $target = Join-Path $out ($_.FullName.Substring($res.Length).TrimStart('\'))
        New-Item -ItemType Directory -Path (Split-Path -Parent $target) -Force | Out-Null
        Copy-Item $_.FullName $target -Force
    }
}

Write-Output "Build OK: $out"
