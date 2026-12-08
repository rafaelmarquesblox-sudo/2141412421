@echo off
title Compilador Automatico - The Hollow v26 ANIMATED
cd /d "%~dp0"

echo [1/3] Preparando Maven portatil...
if not exist "apache-maven-3.9.9\bin\mvn.cmd" (
    powershell -Command "Invoke-WebRequest -Uri 'https://archive.apache.org/dist/maven/maven-3/3.9.9/binaries/apache-maven-3.9.9-bin.zip' -OutFile 'maven.zip'"
    powershell -Command "Expand-Archive -Path 'maven.zip' -DestinationPath '.' -Force"
    del maven.zip
)

echo [2/3] Compilando TheHollow v26 ANIMATED...
call apache-maven-3.9.9\bin\mvn.cmd clean package -DskipTests

if exist "target\TheHollow-26.0-ANIMATED.jar" (
    copy /Y "target\TheHollow-26.0-ANIMATED.jar" "TheHollow-26.0-ANIMATED.jar"
    echo.
    echo ========================================================
    echo SUCESSO! Arquivo pronto: TheHollow-26.0-ANIMATED.jar
    echo Envie esse .JAR para a pasta plugins/ do servidor!
    echo ========================================================
) else (
    echo.
    echo [ERRO] Falha na compilacao. Veja as linhas vermelhas acima.
)
pause
