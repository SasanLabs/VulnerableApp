@echo off
setlocal
set "ERRORLEVEL="
set "compose="
call docker compose version >nul 2>&1 && set "compose=docker compose"
if not defined compose call docker-compose version >nul 2>&1 && set "compose=docker-compose"
if not defined compose (
    echo Docker Compose is required. Install docker compose or docker-compose. 1>&2
    exit /b 1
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
