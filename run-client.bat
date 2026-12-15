@echo off
rem Запуск клиента WarStuff с локальным кэшем Gradle (без перекачки Minecraft).
set "GRADLE_USER_HOME=D:\warstuf\tools\gradle-home"
cd /d "%~dp0"
call gradlew.bat runClient
pause
