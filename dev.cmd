@echo off
rem Starts the database, the backend and the frontend. Parts that already run are left alone.
setlocal
cd /d "%~dp0"

echo [1/3] Database
docker compose up -d --wait
if errorlevel 1 (
    echo.
    echo The database did not start. Open Docker Desktop, wait until it is ready, then run dev again.
    exit /b 1
)

echo [2/3] Backend
netstat -ano | findstr /r /c:":8080 .*LISTENING" >nul
if errorlevel 1 (
    start "DuetMini backend" /d "%~dp0backend" cmd /k .\mvnw.cmd spring-boot:run
) else (
    echo Port 8080 is already in use, so the backend was not started again.
)

echo [3/3] Frontend
netstat -ano | findstr /r /c:":3000 .*LISTENING" >nul
if errorlevel 1 (
    start "DuetMini frontend" /d "%~dp0frontend" cmd /k "(if not exist node_modules npm install) & npm run dev"
) else (
    echo Port 3000 is already in use, so the frontend was not started again.
)

echo.
echo Wait until the backend window shows "Started", then open http://localhost:3000
