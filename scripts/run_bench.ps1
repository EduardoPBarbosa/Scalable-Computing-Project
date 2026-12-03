
# Teste de escalabilidade - computacao escalavel
# Apriori x FP-Growth

param(
    [ValidateSet("apriori", "fpgrowth", "todos")]
    [string]$Algoritmo = "todos",

    [string]$OutputDir = "results"
)

$ErrorActionPreference = "Stop"

Set-Location (Join-Path $PSScriptRoot "..")

# Configuracao experimental
$Threads    = 4
$Xmx        = "2g"
$Support    = "0.005"
$Confidence = "0.5"
$Reps       = 5
$Warmup     = 2
$Sizes      = "10000,30000,50000,70000,90000,110000,130000,150000"
$Jar        = "target/regras-associacao-1.0.jar"
$Csv        = Join-Path $OutputDir "tempos.csv"

if ($Algoritmo -eq "todos") {
    $Algoritmos = @("apriori", "fpgrowth")
} else {
    $Algoritmos = @($Algoritmo)
}

Write-Host "========================================"
Write-Host "TESTE DE ESCALABILIDADE"
Write-Host "========================================"
Write-Host "Algoritmos: $($Algoritmos -join ', ')"
Write-Host "Threads: $Threads"
Write-Host "Memoria maxima: $Xmx"
Write-Host "Suporte: $Support"
Write-Host "Confianca: $Confidence"
Write-Host "Repeticoes: $Reps"
Write-Host "Aquecimentos: $Warmup"
Write-Host "Tamanhos: $Sizes"

# Compilar o projeto
mvn -q clean package

if ($LASTEXITCODE -ne 0) {
    throw "Falha na compilacao Maven"
}

# Verificar se ambos os datasets existem
if (
    -not (Test-Path "datasets/ds1.txt") -or
    -not (Test-Path "datasets/ds2.txt")
) {
    java -jar $Jar gerar --dir datasets --n 150000 --seed 42

    if ($LASTEXITCODE -ne 0) {
        throw "Falha na geracao dos datasets"
    }
}

# Verificar o tamanho dos datasets
foreach ($ds in @("ds1", "ds2")) {
    $Quantidade = (Get-Content "datasets/$ds.txt" | Measure-Object -Line).Lines

    if ($Quantidade -ne 150000) {
        throw "Dataset $ds deve conter 150000 transacoes"
    }
}

# Preparar diretorio de resultados
New-Item -ItemType Directory -Force $OutputDir | Out-Null

# Proteger resultados anteriores
if (Test-Path $Csv) {
    $Data = Get-Date -Format "yyyyMMdd-HHmmss-fff"
    $BackupDir = Join-Path $OutputDir "backup-$Data"

    New-Item -ItemType Directory -Force $BackupDir | Out-Null

    Get-ChildItem $OutputDir -File |
        Where-Object {
            $_.Name -match "^tempos.*\.csv$|^escalabilidade.*\.png$"
        } |
        Move-Item -Destination $BackupDir

    Write-Host "Resultados anteriores preservados em $BackupDir"
}

# Cada combinacao utiliza uma nova JVM
foreach ($ds in @("ds1", "ds2")) {

    foreach ($algo in $Algoritmos) {

        Write-Host ""
        Write-Host "Executando $algo em $ds..."

        java "-Xmx$Xmx" -jar $Jar bench `
            --data "datasets/$ds.txt" `
            --label $ds `
            --algo $algo `
            --threads $Threads `
            --support $Support `
            --confidence $Confidence `
            --sizes $Sizes `
            --reps $Reps `
            --warmup $Warmup `
            --csv $Csv

        if ($LASTEXITCODE -ne 0) {
            throw "Falha no benchmark: $ds / $algo"
        }
    }
}

# Validar quantidade de medicoes
$Esperado = 2 * $Algoritmos.Count * ($Sizes.Split(",").Count) * $Reps
$Medicoes = @(Import-Csv $Csv)
$Obtido = $Medicoes.Count

if ($Obtido -ne $Esperado) {
    throw "Quantidade incorreta: $Obtido de $Esperado medicoes"
}

$Grupos = $Medicoes | Group-Object dataset, algoritmo, n

foreach ($Grupo in $Grupos) {
    if ($Grupo.Count -ne $Reps) {
        throw "Grupo de medicoes invalido: $($Grupo.Name)"
    }
}

# Gerar graficos
python scripts/plot.py $Csv $OutputDir

if ($LASTEXITCODE -ne 0) {
    throw "Falha na geracao dos graficos"
}

Write-Host ""
Write-Host "========================================"
Write-Host "BENCHMARK CONCLUIDO COM SUCESSO"
Write-Host "Medicoes realizadas: $Obtido"
Write-Host "Resultados: $OutputDir"
Write-Host "========================================"
