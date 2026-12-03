# Scalable Computing Project

## Apriori x FP-Growth — Mineração Paralela de Regras de Associação

Projeto desenvolvido para a disciplina de Computação Escalável da Universidade Estadual de Londrina (UEL), ministrada pela Profa. Larissa C. Shimomura.

## 1. Objetivo

Implementar e comparar os algoritmos Apriori e FP-Growth para mineração de conjuntos de itens frequentes e geração de regras de associação, utilizando Java e paralelismo baseado no framework ForkJoin.

O objetivo experimental é analisar o comportamento dos algoritmos conforme o volume de transações aumenta, mantendo condições equivalentes de execução.

## 2. Tecnologias

- Java 17
- Java ForkJoin Framework
- Apache Maven
- Python
- Pandas
- Matplotlib
- Git e GitHub
- Visual Studio Code

## 3. Estrutura do projeto

```text
Scalable-Computing-Project/
├── src/main/java/assoc/
│   ├── apriori/
│   │   └── AprioriMiner.java
│   ├── core/
│   ├── data/
│   └── Main.java
├── scripts/
│   ├── run_bench.ps1
│   └── plot.py
├── datasets/
├── results/
├── out/
├── pom.xml
├── .gitignore
└── README.md
```

O pacote `assoc/fpgrowth` será integrado após a conclusão da implementação do FP-Growth.

As pastas `datasets`, `out` e `target` são geradas localmente durante a execução do projeto.

## 4. Implementação do Apriori

O Apriori identifica conjuntos de itens frequentes por meio de uma abordagem iterativa em níveis.

Inicialmente, são contabilizadas as ocorrências dos itens individuais. A partir dos itens frequentes, são gerados candidatos de tamanhos progressivamente maiores.

A propriedade antimonótona do suporte permite eliminar candidatos que possuem subconjuntos não frequentes.

### Estratégia de paralelização

A contagem dos candidatos é paralelizada utilizando ForkJoinPool.

- As transações são divididas em blocos de processamento.
- Cada tarefa possui um vetor privado de contagem.
- Os candidatos são organizados em uma árvore de prefixos compartilhada para leitura.
- As contagens parciais são combinadas durante a junção das tarefas.
- A geração e a poda dos candidatos são realizadas sequencialmente.

Essa estratégia evita escritas concorrentes nos vetores de contagem e permite distribuir o processamento das transações.

## 5. Datasets

São utilizados dois datasets sintéticos, gerados deterministicamente com a semente 42.

| Dataset | Distribuição | Transações |
|---|---|---:|
| DS1 | Estilo IBM Quest | 150.000 |
| DS2 | Zipf | 150.000 |

O DS1 apresenta padrões de associação inseridos durante a geração dos dados.

O DS2 apresenta uma distribuição desigual das frequências dos itens, baseada na distribuição Zipf.

Os experimentos utilizam prefixos dos datasets completos para aumentar gradualmente o volume de transações.

## 6. Ambiente experimental preliminar

### Software

| Software | Versão |
|---|---|
| OpenJDK Microsoft | 17.0.21.1 LTS |
| Apache Maven | 3.10.2 |
| Python | 3.13.14 |
| Git | 2.56.1 |
| Visual Studio Code | 1.149.0 |

## 7. Compilação

Na raiz do projeto:

```powershell
mvn clean package
```

O arquivo executável será gerado em:

```text
target/regras-associacao-1.0.jar
```

## 8. Geração dos datasets

```powershell
java -jar target/regras-associacao-1.0.jar gerar --dir datasets --n 150000 --seed 42
```

## 9. Execução do Apriori

```powershell
java -Xmx2g -jar target/regras-associacao-1.0.jar minerar --data datasets/ds1.txt --algo apriori --n 150000 --support 0.005 --confidence 0.5 --threads 4 --out out/ds1
```

O programa apresenta a quantidade de itemsets frequentes, regras de associação e tempos de execução.

Os arquivos CSV são gerados na pasta de saída informada.

## 10. Validação

A implementação do Apriori foi validada utilizando:

- Dataset manual com cinco transações.
- DS1 com 20.000 transações.
- DS2 com 20.000 transações.
- Comparação entre execuções com uma e quatro threads.

Os arquivos de itemsets e regras de associação apresentaram resultados idênticos entre as configurações testadas.

No dataset manual, foram encontrados nove itemsets frequentes e doze regras de associação, conforme o resultado esperado.

A validação entre Apriori e FP-Growth será realizada após a integração dos dois algoritmos.

## 11. Metodologia de escalabilidade

| Parâmetro | Valor preliminar |
|---|---|
| Threads | 4 |
| Memória máxima da JVM | 2 GB |
| Suporte mínimo | 0,005 |
| Confiança mínima | 0,5 |
| Repetições | 5 |
| Aquecimentos | 2 |
| Semente dos datasets | 42 |

Tamanhos utilizados:

10.000, 30.000, 50.000, 70.000, 90.000, 110.000, 130.000 e 150.000 transações.

A medição considera o tempo de mineração dos itemsets e de geração das regras de associação, excluindo a leitura dos datasets e a gravação dos arquivos.

Cada combinação de dataset e algoritmo é executada em uma nova JVM. Os resultados são consolidados utilizando a mediana das repetições.

## 12. Reprodução dos experimentos

Instalar as bibliotecas necessárias:

```powershell
python -m pip install pandas matplotlib
```

Benchmark exclusivo do Apriori:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\run_bench.ps1 -Algoritmo apriori -OutputDir results/preliminar
```

Benchmark comparativo, disponível após a integração do FP-Growth:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\run_bench.ps1 -Algoritmo todos -OutputDir results
```

## 13. Resultados preliminares do Apriori

Mediana do tempo total de execução, em milissegundos:

| Transações | DS1 | DS2 |
|---:|---:|---:|
| 10.000 | 42,246 | 20,594 |
| 30.000 | 63,694 | 39,410 |
| 50.000 | 86,207 | 61,210 |
| 70.000 | 118,672 | 84,111 |
| 90.000 | 144,717 | 107,401 |
| 110.000 | 156,296 | 123,621 |
| 130.000 | 170,052 | 142,926 |
| 150.000 | 199,530 | 198,642 |

Foram realizadas 80 medições preliminares, correspondentes a dois datasets, oito tamanhos e cinco repetições.

Os resultados mostram crescimento do tempo de execução conforme aumenta o volume de transações. Entretanto, não permitem concluir isoladamente o ganho de desempenho proporcionado pelo paralelismo, pois o número de threads foi mantido fixo.

Os resultados comparativos definitivos serão adicionados após a integração e validação do FP-Growth.

## 14. Limitações e trabalhos futuros

- A geração de candidatos do Apriori é sequencial.
- O custo computacional depende do suporte mínimo escolhido.
- Os vetores privados de contagem possuem custo adicional de memória.
- A comparação sistemática de diferentes quantidades de threads pode ser utilizada para avaliar speedup e eficiência.
- A paralelização da geração de candidatos pode ser investigada em trabalhos futuros.

## 15. Declaração de uso de inteligência artificial

As ferramentas de inteligência artificial foram utilizadas como apoio ao desenvolvimento, à documentação e à preparação dos experimentos.

| Arquivo ou componente | Uso de IA | Finalidade |
|---|---|---|
| `scripts/run_bench.ps1` | Automação e revisão dos testes de escalabilidade. |
| `scripts/plot.py` | Tratamento dos resultados e geração dos gráficos. |
| `README.md` | Organização da documentação e da metodologia experimental. |
| Testes do Apriori | Orientação dos procedimentos de validação e interpretação dos resultados. |

Os resultados experimentais apresentados foram obtidos por meio da execução real do programa.

## 16. Integrantes

**Universidade Estadual de Londrina — UEL**

**Disciplina:** Computação Escalável

**Docente:** Profa. Larissa C. Shimomura

### Dupla responsável pelo Apriori

- Luiz Gustavo
- Eduardo

### Dupla responsável pelo FP-Growth

- Heitor
- Partick

## 17. Situação do desenvolvimento

- [x] Núcleo compartilhado em Java.
- [x] Implementação do Apriori.
- [x] Paralelização do Apriori com ForkJoin.
- [x] Validação do Apriori.
- [x] Integração do Apriori na branch main.
- [x] Benchmark preliminar do Apriori.
- [ ] Integração do FP-Growth.
- [ ] Validação comparativa.
- [ ] Benchmark comparativo definitivo.
- [ ] Gráficos comparativos finais.
- [ ] Revisão final da documentação.