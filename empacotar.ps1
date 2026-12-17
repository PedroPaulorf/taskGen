# Gera o taskGen para Windows com o Java embutido (quem baixa não precisa instalar o Java).
#
#   .\empacotar.ps1              -> dist\taskGen-windows.zip (extrair e abrir taskGen.exe)
#   .\empacotar.ps1 -Tipo exe    -> dist\taskGen-<versão>.exe (instalador; precisa do WiX Toolset 3 no PATH)
#
# Requisitos: JDK 21+ (com jpackage) e Maven.

param(
    [ValidateSet("zip", "exe")]
    [string]$Tipo = "zip"
)

$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
# a versão vem do pom.xml (a mesma que aparece no título da janela)
$versao = ([xml](Get-Content -Raw -Encoding UTF8 pom.xml)).project.version
Write-Host "taskGen $versao"

Write-Host "1/3 Compilando e testando..."
mvn -q clean package
if ($LASTEXITCODE -ne 0) { throw "mvn package falhou" }

# o jpackage quer o jar principal e as bibliotecas na mesma pasta de entrada
$entrada = "target\jpackage-entrada"
New-Item -ItemType Directory -Force "$entrada\libs" | Out-Null
Copy-Item "target\taskgen.jar" $entrada
Copy-Item "target\libs\*" "$entrada\libs"
Remove-Item -Recurse -Force dist -ErrorAction SilentlyContinue

$comum = @(
    "--name", "taskGen",
    "--app-version", $versao,
    "--vendor", "taskGen",
    "--description", "Agenda de estudos com sessões de foco",
    "--input", $entrada,
    "--main-jar", "taskgen.jar",
    "--main-class", "com.apptarefas.Launcher",
    "--java-options", "--enable-native-access=ALL-UNNAMED",
    # jdk.localedata com "pt" (só pt-BR não basta): sem isso os dias e meses saem em inglês ("SUN", "Dec")
    "--add-modules", "java.se,jdk.unsupported,jdk.jfr,jdk.jsobject,jdk.accessibility,jdk.localedata",
    "--jlink-options", "--strip-debug --no-header-files --no-man-pages --include-locales=en,pt,pt-BR",
    "--dest", "dist"
)

Write-Host "2/3 Gerando com jpackage ($Tipo)..."
if ($Tipo -eq "exe") {
    jpackage --type exe @comum --win-shortcut --win-menu --win-dir-chooser
    if ($LASTEXITCODE -ne 0) { throw "jpackage falhou (o WiX Toolset 3 está instalado?)" }
    Write-Host "3/3 Pronto: dist\taskGen-$versao.exe"
} else {
    jpackage --type app-image @comum
    if ($LASTEXITCODE -ne 0) { throw "jpackage falhou" }
    Compress-Archive -Path "dist\taskGen" -DestinationPath "dist\taskGen-windows.zip" -Force
    Write-Host "3/3 Pronto: dist\taskGen-windows.zip (extraia e abra taskGen\taskGen.exe)"
}
