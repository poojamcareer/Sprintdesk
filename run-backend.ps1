# Starts Spring Boot on port 8081 for local development.
$ErrorActionPreference = 'Stop'

foreach ($name in 'SPRINTDESK_DB_PASSWORD', 'SPRINTDESK_JWT_SECRET') {
    if (-not (Get-Item "Env:$name" -ErrorAction SilentlyContinue)) {
        throw "Environment variable $name is not set in this terminal."
    }
}

$env:SERVER_PORT = '8081'
Set-Location "$PSScriptRoot\backend"
.\mvnw spring-boot:run