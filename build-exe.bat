@echo off
rem Gera de novo dist\taskGen\taskGen.exe (e dist\taskGen-windows.zip) a partir do codigo atual.
rem Rode depois de cada atualizacao:  build-exe.bat
rem Requisitos: JDK 21+ (com jpackage) e Maven no PATH.
setlocal
cd /d "%~dp0"

echo Fechando o taskGen.exe, se estiver aberto...
taskkill /IM taskGen.exe /F >nul 2>&1
rem da um tempo para o Windows soltar os arquivos
ping -n 3 127.0.0.1 >nul

echo Apagando a versao antiga em dist\ ...
if exist dist rmdir /s /q dist
if exist dist (
    echo Nao consegui apagar a pasta dist. Feche o taskGen e o Explorer nessa pasta e tente de novo.
    exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0empacotar.ps1"
if errorlevel 1 (
    echo.
    echo Falhou. Veja a mensagem acima.
    exit /b 1
)

echo.
echo Pronto: dist\taskGen\taskGen.exe
echo         dist\taskGen-windows.zip  ^(para compartilhar^)
endlocal
