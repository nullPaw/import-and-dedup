Run the metadata importer without typing commands

Two small launchers are provided so you can start the application by double-clicking a file in Windows Explorer.

Prerequisite
- Build the project first: mvn -DskipTests package

Launchers
- Start-ImportApplication.bat
  - Opens a new cmd window and runs: java -jar target\metadata-importer-0.0.1-SNAPSHOT.jar
  - Use when you prefer a cmd window.

- Start-ImportApplication.ps1
  - Starts the jar via PowerShell.
  - Note: on some systems you might need to set the execution policy or right-click & 'Run with PowerShell'.

Notes
- Both scripts expect the built JAR to be in `target/` with the standard name produced by the build.
- These are minimal launchers and do not change application behavior. They only make it easier to start the CLI without opening a terminal manually.
