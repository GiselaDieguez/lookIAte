# Compila lookIAte-IA y copia su biblioteca a libs/, que es lo que usa Render.
# Correrlo cada vez que cambie lookIAte-IA:  .\scripts\actualizar-ia.ps1
$ErrorActionPreference = 'Stop'
$api = Split-Path $PSScriptRoot -Parent
$ia = Join-Path (Split-Path $api -Parent) 'lookIAte-IA'
Push-Location $ia
try {
    .\mvnw.cmd -q install
    if ($LASTEXITCODE -ne 0) { throw 'lookIAte-IA no compila o fallan sus tests' }
} finally { Pop-Location }
Copy-Item "$ia\target\lookIAte-IA-0.0.1-SNAPSHOT.jar" "$api\libs\lookIAte-IA.jar" -Force
Copy-Item "$ia\pom.xml" "$api\libs\lookIAte-IA.pom" -Force
Write-Host 'Listo: libs/ actualizado.'
