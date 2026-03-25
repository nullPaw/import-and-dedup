# PowerShell launcher to run the metadata importer
# Double-clicking this script will open PowerShell and run the JAR.

param(
    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]]$AppArgs
)

$jar = "target\metadata-importer-0.0.1-SNAPSHOT.jar"
if (-not (Test-Path $jar)) {
    Write-Host "Jar not found at $jar. Build first with: mvn -DskipTests package" -ForegroundColor Yellow
    pause
    exit 1
}

# Run Java in the current PowerShell process so stdin stays interactive.
& java -jar $jar @AppArgs
exit $LASTEXITCODE
