@echo off
setlocal
title NCIA Tester V2 - Build
set "BASE=%~dp0"
cd /d "%BASE%"

set "JDK=%JAVA_HOME%"
if "%JDK%"=="" set "JDK=D:\Program Files\Java\jdk1.8.0_121"
set "JAVAC=%JDK%\bin\javac.exe"
set "JAR=%JDK%\bin\jar.exe"

if not exist "%JAVAC%" (
  echo [ERROR] JDK 8 not found: %JAVAC%
  echo [ERROR] Set JAVA_HOME to a JDK 8 installation.
  exit /b 1
)

if exist "%BASE%build\classes" rmdir /s /q "%BASE%build\classes"
mkdir "%BASE%build\classes"
dir /s /b "%BASE%src\*.java" > "%BASE%build\sources.txt"

"%JAVAC%" -encoding UTF-8 -source 1.8 -target 1.8 -cp "%BASE%lib\*" -d "%BASE%build\classes" @"%BASE%build\sources.txt"
if errorlevel 1 (
  echo [ERROR] Compile failed.
  exit /b 1
)

REM No resource bundles are needed: the output format is fixed in the classes.

"%JAR%" cf "%BASE%lib\ncia-tester.jar" -C "%BASE%build\classes" .
echo [OK] lib\ncia-tester.jar built.
endlocal
