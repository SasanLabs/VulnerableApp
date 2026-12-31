@echo off
setlocal
set "ERRORLEVEL="
call docker compose version >nul 2>&1
if %ERRORLEVEL% EQU 0 (
    set "compose=docker compose"
) else (
    call docker-compose version >nul 2>&1
    if errorlevel 1 (
        echo Docker Compose is required. Install docker compose or docker-compose. 1>&2
        exit /b 1
    )
    set "compose=docker-compose"
)

echo Building local VulnerableApp image...
call gradlew.bat jibDockerBuild

if %ERRORLEVEL% NEQ 0 (
    echo Gradle build failed!
    exit /b %ERRORLEVEL%
)

echo Starting VulnerableApp with Modern UI (Facade)...
call %compose% -f docker-compose.local.yml up
exit /b %ERRORLEVEL%
