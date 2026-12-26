@echo off
setlocal
cd /d "%~dp0"
if not exist "jdk\bin\javac.exe" (
  echo Lade Java 25 herunter, nur beim ersten Mal...
  curl -L -f -o jdk.zip "https://api.adoptium.net/v3/binary/latest/25/ga/windows/x64/jdk/hotspot/normal/eclipse" || goto fehler
  if not exist jdk mkdir jdk
  tar -xf jdk.zip -C jdk --strip-components=1 || goto fehler
  del jdk.zip
)
set "JAVA_HOME=%~dp0jdk"
echo Baue die Mod. Das kann einige Minuten dauern, Fenster offen lassen...
call gradlew.bat build > bau-log.txt 2>&1
if errorlevel 1 goto fehler
copy /y "build\libs\timbim-essentials-1.0.0.jar" "%~dp0" >nul || goto fehler
echo FERTIG. Zieh timbim-essentials-1.0.0.jar in Modrinth rein.
explorer /select,"%~dp0timbim-essentials-1.0.0.jar"
pause
exit /b 0
:fehler
echo FEHLER. Schick mir die Datei bau-log.txt oder ein Foto von diesem Fenster.
pause
exit /b 1
