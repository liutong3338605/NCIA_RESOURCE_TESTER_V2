@echo off
setlocal
REM A site CLASSPATH (e.g. another JacORB install) must not leak into this tool.
set "CLASSPATH="
title NCIA Tester V2 - Alarm Receive

set "BASE=%~dp0"
cd /d "%BASE%"

set "JRE=%BASE%jre\win\bin\java.exe"
if not exist "%JRE%" (
  echo [WARN] Bundled Windows JRE not found: %BASE%jre\win
  echo [WARN] Falling back to system java
  set "JRE=java"
)

set "CP=%BASE%config;%BASE%lib\*"

REM Dedicated launcher for real-time alarm receiving (-a).
REM Runs until Ctrl+C; extra args such as --duration 60 are forwarded.
"%JRE%" -Xms128M -Xmx1024M "-Djacorb.home=%BASE%JacORB" ^
  -Dorg.omg.CORBA.ORBClass=org.jacorb.orb.ORB ^
  -Dorg.omg.CORBA.ORBSingletonClass=org.jacorb.orb.ORBSingleton ^
  -Dncia.version=2.0.0 ^
  -cp "%CP%" com.raisecom.ncia.tester.Main -a %*

set "RC=%ERRORLEVEL%"
endlocal & exit /b %RC%
