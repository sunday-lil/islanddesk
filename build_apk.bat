@echo off
setlocal
rem ============================================================
rem  IslandDesk () APK build
rem  JDK 26 + Gradle 9.9.1 + AGP 9.5.1
rem  Non-ASCII path workaround: sync to %TEMP% first
rem ============================================================

set GRADLE_BIN=D:\\toolchain\\gradle-9.9.1\\bin\\gradle.bat
set ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk

if not exist "%GRADLE_BIN%" goto nogradle
if not exist "%ANDROID_HOME%\platforms\android-37.0" goto nosdk
if not defined JAVA_HOME goto nojava

set SRC=%~dp0
set PROJ=%SRC%android
set WORK=%TEMP%\islanddesk_android

echo [1/3] sync
if exist "%WORK%" rmdir /s /q "%WORK%"
mkdir "%WORK%"
xcopy "%PROJ%\app" "%WORK%\app" /E /I /Y /Q >nul
copy /Y "%PROJ%\build.gradle.kts" "%WORK%\" >nul
copy /Y "%PROJ%\settings.gradle.kts" "%WORK%\" >nul
copy /Y "%PROJ%\gradle.properties" "%WORK%\" >nul
copy /Y "%PROJ%\local.properties" "%WORK%\" >nul

echo [2/3] build
cd /d "%WORK%"
call "%GRADLE_BIN%" assembleDebug --no-daemon
if errorlevel 1 goto fail

echo [3/3] copy back
copy /Y "%WORK%\app\build\outputs\apk\debug\app-debug.apk" "%SRC%islanddesk.apk" >nul
echo.
echo APK: %SRC%islanddesk.apk
pause
exit /b 0

:nogradle
echo [ERROR] Gradle not found: %GRADLE_BIN%
pause
exit /b 1
:nosdk
echo [ERROR] Android SDK 37 not found
pause
exit /b 1
:nojava
echo [ERROR] JAVA_HOME not set
pause
exit /b 1
:fail
echo.
echo BUILD FAILED
pause
exit /b 1
