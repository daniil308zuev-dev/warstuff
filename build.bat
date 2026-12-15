@echo off
rem Сборка мода WarStuff (jar в build\libs).
set "GRADLE_USER_HOME=D:\warstuf\tools\gradle-home"
cd /d "%~dp0"
call gradlew.bat build
pause
