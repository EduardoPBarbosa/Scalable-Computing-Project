# Teste de escalabilidade (Windows / PowerShell). Uso: .\scripts\run_bench.ps1
$ErrorActionPreference = "Stop"

$Threads    = 4
$Xmx        = "2g"
$Support    = "0.01"
$Confidence = "0.5"
$Reps       = 5
$Warmup     = 2
$Jar        = "target/regras-associacao-1.0.jar"
$Csv        = "results/tempos.csv"

mvn -q -DskipTests package
if ($LASTEXITCODE -ne 0) { throw "Falha no mvn package" }

if (-not (Test-Path "datasets/ds1.txt")) {
    java -jar $Jar gerar --dir datasets --n 150000 --seed 42
}
if (Test-Path $Csv) { Remove-Item $Csv }

# Uma JVM nova para cada (dataset, algoritmo): mesmos limites para todos.
foreach ($ds in @("ds1", "ds2")) {
    foreach ($algo in @("apriori", "fpgrowth")) {
        java "-Xms$Xmx" "-Xmx$Xmx" -jar $Jar bench `
            --data "datasets/$ds.txt" --label $ds --algo $algo `
            --threads $Threads --support $Support --confidence $Confidence `
            --reps $Reps --warmup $Warmup --csv $Csv
        if ($LASTEXITCODE -ne 0) { throw "Falha no bench ($ds, $algo)" }
    }
}

python scripts/plot.py $Csv results