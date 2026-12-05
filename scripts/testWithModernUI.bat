@echo off
setlocal
set "ERRORLEVEL="
call docker compose version >nul 2>&1 && goto build
echo Docker Compose is required. Install the Docker Compose plugin and verify with "docker compose version". 1>&2
exit /b 1

:build
echo Building local VulnerableApp image...
call gradlew.bat jibDockerBuild

if %ERRORLEVEL% NEQ 0 (
    echo Gradle build failed!
    exit /b %ERRORLEVEL%
)

echo Starting VulnerableApp with Modern UI (Facade)...
call docker compose -f docker/compose/docker-compose.local.yml up
exit /b %ERRORLEVEL%
