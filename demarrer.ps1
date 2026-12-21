# Compile puis démarre les micro-services, chacun dans sa fenêtre, avec une mémoire limitée.
# Keycloak et Kafka doivent déjà être démarrés (voir README.md).
#   powershell -ExecutionPolicy Bypass -File .\demarrer.ps1
#   -SansCompilation : relance sans recompiler        -Services credit-service : un seul service
# Les variables OPENAI_API_KEY, TELEGRAM_BOT_TOKEN... définies dans ce terminal sont transmises aux services.
param(
    [string[]]$Services = @('config-service', 'discovery-service', 'customer-service', 'ebank-service',
        'credit-service', 'analytics-service', 'gateway-service', 'ebank-ai-agent'),
    [switch]$SansCompilation
)
$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { 'java' }

foreach ($port in 8080, 9092) {
    if (-not (Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue)) {
        $nom = if ($port -eq 8080) { 'Keycloak' } else { 'Kafka' }
        Write-Warning "$nom ne répond pas sur le port $port : démarrez-le (voir README.md)."
    }
}

if (-not $SansCompilation) {
    foreach ($service in $Services) {
        Write-Host "Compilation de $service..."
        mvn -q -f "$PSScriptRoot\$service\pom.xml" package -DskipTests
        if ($LASTEXITCODE -ne 0) { Write-Error "La compilation de $service a échoué."; exit 1 }
    }
}

foreach ($service in $Services) {
    $dossier = "$PSScriptRoot\$service"
    $jar = "target\$service-0.0.1-SNAPSHOT.jar"
    $options = '-Xmx160m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k'
    Start-Process cmd.exe -WorkingDirectory $dossier -ArgumentList "/k title $service & `"$java`" $options -jar $jar"
    Write-Host "$service démarré dans sa fenêtre"
    # La configuration et l'annuaire doivent être prêts avant les autres services
    $port = @{ 'config-service' = 8888; 'discovery-service' = 8761 }[$service]
    if ($port) {
        for ($i = 0; $i -lt 60 -and -not (Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue); $i++) {
            Start-Sleep 1
        }
    }
}
Write-Host 'Attendez environ une minute que les services soient visibles dans Eureka : http://localhost:8761'
