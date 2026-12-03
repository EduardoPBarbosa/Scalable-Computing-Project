"""Gera os graficos de escalabilidade a partir de results/tempos.csv.

Uso: python scripts/plot.py [results/tempos.csv] [results]
Saida: um grafico por dataset (tempo total) e um por dataset (so itemsets frequentes),
cada um com uma linha por algoritmo. Cada ponto e a MEDIANA das repeticoes.
"""
import sys
from pathlib import Path

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
import pandas as pd

csv = Path(sys.argv[1] if len(sys.argv) > 1 else "results/tempos.csv")
out = Path(sys.argv[2] if len(sys.argv) > 2 else "results")
out.mkdir(parents=True, exist_ok=True)

df = pd.read_csv(csv)
med = (df.groupby(["dataset", "algoritmo", "n"], as_index=False)
         [["itemset_ms", "regra_ms", "total_ms"]].median())
med.to_csv(out / "tempos_mediana.csv", index=False)

estilos = {"apriori": ("o", "-"), "fpgrowth": ("s", "--")}
for coluna, sufixo, titulo in [("total_ms", "total", "tempo total (itemsets + regras)"),
                               ("itemset_ms", "itemsets", "tempo da busca de itemsets")]:
    for ds, g in med.groupby("dataset"):
        plt.figure(figsize=(7, 4.5))
        for alg, h in g.groupby("algoritmo"):
            h = h.sort_values("n")
            marcador, linha = estilos.get(alg, ("^", "-."))
            plt.plot(h["n"], h[coluna], marker=marcador, linestyle=linha, label=alg)
        plt.title(f"Analise de escalabilidade - {ds} ({titulo})")
        plt.xlabel("Tamanho do dataset (numero de transacoes)")
        plt.ylabel("Tempo de execucao (ms)")
        plt.grid(True, alpha=0.3)
        plt.legend()
        plt.tight_layout()
        plt.savefig(out / f"escalabilidade_{ds}_{sufixo}.png", dpi=150)
        plt.close()
print("Graficos salvos em", out)