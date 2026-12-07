@echo off
setlocal EnableDelayedExpansion
title Gas Ops Copilot

cd /d "%~dp0"

rem 1. Auto-create .env from .env.example if missing (.env is gitignored)
if not exist ".env" (
    if exist ".env.example" (
        copy ".env.example" ".env" >nul
        echo [INFO] Created .env from .env.example.
        echo [ACTION] Please open .env with Notepad, set your DEEPSEEK_API_KEY, and double-click start.bat again.
        echo.
        pause
        exit /b 1
    )
)

rem 2. Load environment variables from .env
if exist ".env" (
    for /f "usebackq tokens=1,* delims==" %%A in (".env") do (
        set "KEY=%%A"
        set "VAL=%%B"
        if not "!KEY!"=="" if not "!KEY:~0,1!"=="#" (
            set "!KEY!=!VAL!"
        )
    )
)

rem 3. Validate DEEPSEEK_API_KEY
if "%DEEPSEEK_API_KEY%"=="" goto :missing_key
if "%DEEPSEEK_API_KEY%"=="your_deepseek_api_key_here" goto :missing_key

rem 4. Use local JDK 17 if installed at default path
if exist "C:\Program Files\Java\jdk-17.0.12\bin\java.exe" (
    set "JAVA_HOME=C:\Program Files\Java\jdk-17.0.12"
    set "PATH=!JAVA_HOME!\bin;!PATH!"
)

echo ========================================================
echo   Starting Gas Ops Copilot...
echo   JDK : !JAVA_HOME!
echo   URL : http://localhost:8088
echo   Stop: Press Ctrl + C in this window
echo ========================================================
echo.

call mvn spring-boot:run

echo.
echo [INFO] Service stopped.
pause
exit /b 0

:missing_key
echo [ERROR] DEEPSEEK_API_KEY is not configured!
echo Please open .env in this folder, set DEEPSEEK_API_KEY, and run start.bat again.
echo.
pause
exit /b 1