@echo off
chcp 65001 >nul
title SmartTask Manager — Application Console (Phase 1)
cd /d "%~dp0"

set "JDK_DIR=%USERPROFILE%\.jdks\openjdk-27.0.1.1"
if exist "%JDK_DIR%\bin\java.exe" (
    set "JAVA_EXE=%JDK_DIR%\bin\java.exe"
) else (
    set "JAVA_EXE=java"
)

set "M2=%USERPROFILE%\.m2\repository"
set "MP=target\classes;%M2%\com\mysql\mysql-connector-j\9.5.0\mysql-connector-j-9.5.0.jar;%M2%\com\google\protobuf\protobuf-java\4.31.1\protobuf-java-4.31.1.jar;%M2%\org\openjfx\javafx-controls\23.0.2\javafx-controls-23.0.2-win.jar;%M2%\org\openjfx\javafx-fxml\23.0.2\javafx-fxml-23.0.2-win.jar;%M2%\org\openjfx\javafx-graphics\23.0.2\javafx-graphics-23.0.2-win.jar;%M2%\org\openjfx\javafx-base\23.0.2\javafx-base-23.0.2-win.jar"

"%JAVA_EXE%" -p "%MP%" -m ma.emsi.taskmanager/ma.emsi.taskmanager.console.ConsoleApp
pause
