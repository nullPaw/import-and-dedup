@echo off
setlocal
:: Small launcher to run the metadata importer JAR in a new console window
:: Double-click this file to open a terminal and run the app interactively.

set JAR=target\metadata-importer-0.0.1-SNAPSHOT.jar
if not exist "%JAR%" (
  echo Jar not found at %JAR%. Build first with: mvn -DskipTests package
  pause
  exit /b 1
)

:: Start a new cmd window and run the jar; keep the window open after exit with cmd /k
start "Metadata Importer" cmd /k "java -jar "%JAR%" %*"

endlocal
