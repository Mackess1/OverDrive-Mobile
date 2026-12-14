@echo off
setlocal
cd /d "%~dp0"

rem Find the Android SDK (Android Studio's default location unless ANDROID_HOME is set)
if "%ANDROID_HOME%"=="" set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
if not exist "%ANDROID_HOME%\platforms" (
  echo Android SDK not found at %ANDROID_HOME%
  echo Open this folder in Android Studio once, or set ANDROID_HOME.
  pause
  exit /b 1
)
echo sdk.dir=%ANDROID_HOME:\=\\%> local.properties

rem Use Android Studio's bundled Java if no JAVA_HOME is set
if "%JAVA_HOME%"=="" if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jbr"

call gradlew.bat assembleRelease
if errorlevel 1 (
  echo.
  echo Build failed - copy the error above and send it to Claude.
  pause
  exit /b 1
)
copy /y "app\build\outputs\apk\release\app-release.apk" "OverDriveRemote.apk" >nul
echo.
echo Done: %~dp0OverDriveRemote.apk
explorer /select,"%~dp0OverDriveRemote.apk"
pause
