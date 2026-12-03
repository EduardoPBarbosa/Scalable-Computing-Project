
# Scalable Computing Project

## Apriori x FP-Growth — Mineração Paralela de Regras de Associação

Projeto desenvolvido para a disciplina de Computação Escalável da Universidade Estadual de Londrina (UEL), ministrada pela Profa. Larissa C. Shimomura.

---

## 1. Objetivo

Implementar e comparar os algoritmos Apriori e FP-Growth para mineração de conjuntos de itens frequentes e geração de regras de associação, utilizando Java e paralelismo baseado no framework ForkJoin.

O objetivo principal é analisar o comportamento das implementações conforme o volume de transações aumenta, considerando diferentes distribuições de dados e mantendo condições equivalentes de execução.

## 2. Integrantes

**Universidade:** Universidade Estadual de Londrina (UEL)

**Disciplina:** Computação Escalável

**Docente:** Profa. Larissa C. Shimomura

### Dupla responsável pelo Apriori

- Eduardo P. Barbosa
- Luiz Gustavo B. Giroto

### Dupla responsável pelo FP-Growth

- Heitor Oliveira Nunes
- Patrick Mendes Bisolato

## 3. Tecnologias utilizadas

- Java 17
- Java ForkJoin Framework
- Apache Maven
- Python
- Pandas
- Matplotlib
- Windows PowerShell
- Git
- GitHub
- Visual Studio Code

## 4. Estrutura do projeto

```text
Scalable-Computing-Project/
├── src/
│   └── main/
│       └── java/
│           └── assoc/
│               ├── apriori/
│               │   └── AprioriMiner.java
│               ├── fpgrowth/
│               │   ├── FPGrowthMiner.java
│               │   ├── FPTree.java
│               │   └── FPNode.java
│               ├── core/
│               ├── data/
│               └── Main.java
├── scripts/
│   ├── run_bench.ps1
│   └── plot.py
├── results/
│   ├── preliminar/
│   │   ├── tempos_apriori.csv
│   │   ├── tempos_mediana.csv
│   │   ├── escalabilidade_ds1_total.png
│   │   ├── escalabilidade_ds2_total.png
│   │   ├── escalabilidade_ds1_itemsets.png
│   │   └── escalabilidade_ds2_itemsets.png
│   ├── tempos.csv
│   ├── tempos_mediana.csv
│   ├── escalabilidade_ds1_total.png
│   ├── escalabilidade_ds2_total.png
│   ├── escalabilidade_ds1_itemsets.png
│   └── escalabilidade_ds2_itemsets.png
├── pom.xml
├── .gitignore
└── README.md
```

As pastas `datasets`, `out` e `target` são geradas localmente durante a utilização do projeto.

A pasta `results/preliminar` contém os experimentos realizados exclusivamente com o Apriori antes da integração do FP-Growth.

Os arquivos diretamente localizados em `results` correspondem ao benchmark comparativo definitivo.

## 5. Fundamentação teórica

### 5.1. Mineração de regras de associação

A mineração de regras de associação tem como objetivo identificar relações entre itens presentes em conjuntos de transações.

Uma regra de associação possui a forma:

X → Y

Em que X e Y são conjuntos de itens disjuntos.

Duas métricas fundamentais são utilizadas:

- **Suporte:** proporção de transações que contêm determinado conjunto de itens.
- **Confiança:** proporção de transações que contêm Y entre aquelas que contêm X.

O suporte de uma regra corresponde ao suporte da união de seus conjuntos de itens.

A confiança é calculada pela divisão do suporte de X ∪ Y pelo suporte de X.

Os algoritmos implementados identificam os itemsets que satisfazem o suporte mínimo. Posteriormente, o núcleo compartilhado gera as regras que satisfazem a confiança mínima.

## 6. Algoritmo Apriori

O Apriori realiza a mineração de itemsets frequentes por meio de uma abordagem iterativa em níveis.

Inicialmente, são identificados os itens individuais que atendem ao suporte mínimo.

A partir desses itens, são gerados candidatos de tamanho dois. Os candidatos são contabilizados e filtrados, produzindo novos conjuntos frequentes.

O processo continua para conjuntos de tamanhos progressivamente maiores até que não existam novos candidatos frequentes.

### 6.1. Propriedade antimonótona

O Apriori utiliza a propriedade antimonótona do suporte.

Se um conjunto de itens não é frequente, nenhum de seus superconjuntos pode ser frequente.

Consequentemente, candidatos que possuem subconjuntos não frequentes podem ser eliminados antes da etapa de contagem.

Essa propriedade reduz a quantidade de combinações que precisam ser analisadas.

### 6.2. Estratégia de paralelização

A implementação utiliza o framework ForkJoin para paralelizar a contagem dos candidatos.

A estratégia consiste em:

1. Realizar a contagem inicial dos itens individuais.
2. Gerar candidatos a partir dos itemsets frequentes do nível anterior.
3. Organizar os candidatos em uma árvore de prefixos.
4. Dividir as transações em blocos de processamento.
5. Contabilizar os candidatos em paralelo.
6. Combinar os vetores de contagem durante o join.
7. Filtrar os candidatos utilizando o suporte mínimo.
8. Repetir o processo até não existirem novos itemsets frequentes.

Cada tarefa utiliza um vetor privado de contagem.

A árvore de prefixos dos candidatos é compartilhada apenas para leitura durante a contagem.

Essa abordagem evita escritas concorrentes sobre o mesmo vetor de contagem e permite distribuir o processamento das transações entre as threads disponíveis.

A geração e a poda dos candidatos permanecem sequenciais.

### 6.3. Limitações do Apriori

- Necessidade de gerar candidatos explicitamente.
- Possibilidade de crescimento combinatório da quantidade de candidatos.
- Necessidade de percorrer as transações em diferentes níveis.
- Custo adicional de memória dos vetores privados de contagem.
- Existência de etapas sequenciais que limitam o potencial de aceleração paralela.

## 7. Algoritmo FP-Growth

O FP-Growth utiliza uma estrutura denominada Frequent Pattern Tree (FP-Tree), que representa as transações por meio do compartilhamento de prefixos.

Diferentemente do Apriori, o FP-Growth não necessita gerar explicitamente todos os candidatos de cada nível.

Inicialmente, os itens são contabilizados e aqueles que não atingem o suporte mínimo são descartados.

Os itens frequentes são ordenados por frequência decrescente, utilizando o identificador do item como critério de desempate.

As transações filtradas e ordenadas são inseridas na FP-Tree.

A mineração ocorre de maneira recursiva por meio da construção e exploração de árvores condicionais.

### 7.1. Estrutura FPNode

A classe `FPNode` representa os nós da FP-Tree.

Cada nó contém:

- Identificador interno do item.
- Contagem de ocorrências.
- Referência ao nó pai.
- Array de nós filhos.
- Quantidade de filhos.

Os filhos são armazenados em arrays ordenados pelo identificador interno dos itens.

Essa organização permite utilizar busca binária para localizar os filhos e evita a necessidade de manter um HashMap em cada nó.

### 7.2. Estrutura FPTree

A classe `FPTree` é responsável por representar e manipular a árvore de padrões frequentes.

Suas principais operações são:

- `insert()`: insere caminhos e atualiza as contagens dos nós.
- `absorb()`: incorpora outra árvore durante a fusão.
- `merge()`: combina recursivamente os nós correspondentes.
- `rebuildHeader()`: reconstrói a tabela de referências aos nós dos itens.
- `addToHeader()`: adiciona referências de nós à tabela de cabeçalhos.

A fusão das árvores soma as contagens dos nós correspondentes e incorpora as subárvores que ainda não existem na árvore de destino.

### 7.3. Estratégia de paralelização

A implementação do FP-Growth utiliza três etapas principais.

#### Etapa 1 — Contagem dos itens

A frequência dos itens individuais é calculada utilizando o componente compartilhado `ItemCounter`.

Os itens infrequentes são descartados, e os itens restantes são ordenados de maneira determinística.

#### Etapa 2 — Construção paralela da FP-Tree

A classe `BuildTask`, baseada em `RecursiveTask`, divide recursivamente as transações em blocos.

Cada tarefa constrói uma árvore parcial independente.

Durante o join, as árvores parciais são combinadas utilizando o método `absorb()`.

Após a construção da árvore completa, o método `rebuildHeader()` reconstrói a tabela de cabeçalhos e atualiza a quantidade de nós.

#### Etapa 3 — Mineração paralela

A mineração utiliza as classes `MineTask` e `ItemTask`.

Cada tarefa de item identifica seu suporte e constrói sua árvore condicional, quando necessário.

As árvores condicionais são mineradas recursivamente.

Os resultados parciais são armazenados em mapas independentes e posteriormente combinados.

Árvores com menos de 1.000 nós são mineradas sequencialmente, buscando evitar o custo excessivo de criação de tarefas paralelas.

O mecanismo de work-stealing do ForkJoin auxilia na distribuição das tarefas entre as threads.

### 7.4. Limitações do FP-Growth

- Custo de construção das árvores parciais.
- Custo de fusão das árvores durante o join.
- Necessidade de construir árvores condicionais.
- Consumo de memória associado aos nós e suas referências.
- Desempenho dependente da capacidade de compartilhamento de prefixos.
- Sobrecarga potencial de criação e combinação de tarefas.

## 8. Comparação das estratégias paralelas

| Característica | Apriori | FP-Growth |
|---|---|---|
| Estratégia de mineração | Iterativa em níveis | Recursiva |
| Geração explícita de candidatos | Sim | Não |
| Estrutura principal | Árvore de prefixos de candidatos | FP-Tree de transações |
| Paralelismo de dados | Contagem por blocos | Contagem e construção por blocos |
| Paralelismo da mineração | Contagem paralela | Tarefas por item e árvores condicionais |
| Resultados parciais | Vetores de contagem | Árvores e mapas |
| Combinação de resultados | Soma dos vetores | Fusão de árvores e mapas |
| Framework | ForkJoin | ForkJoin |

Ambas as implementações utilizam estruturas locais por tarefa, reduzindo a necessidade de escritas concorrentes sobre estruturas compartilhadas.

## 9. Núcleo compartilhado

Os algoritmos implementam a interface `AssociationMiner`.

O núcleo compartilhado disponibiliza componentes responsáveis por:

- Representação das transações.
- Representação dos itemsets.
- Contagem inicial dos itens.
- Configuração do paralelismo.
- Geração das regras de associação.
- Medição dos tempos de execução.
- Leitura e geração dos datasets.
- Gravação dos resultados.

O compartilhamento desses componentes permite que os algoritmos sejam executados sob condições equivalentes, utilizando a mesma interface e o mesmo formato de saída.

A geração das regras de associação é realizada pelo mesmo componente para ambos os algoritmos.

## 10. Datasets

Foram utilizados dois datasets sintéticos, gerados deterministicamente com a semente 42.

| Dataset | Distribuição | Transações |
|---|---|---:|
| DS1 | Estilo IBM Quest | 150.000 |
| DS2 | Zipf | 150.000 |

### DS1 — Quest

Dataset sintético com padrões de associação inseridos durante a geração dos dados.

A presença desses padrões permite avaliar o comportamento dos algoritmos em um ambiente com associações estruturadas entre os itens.

### DS2 — Zipf

Dataset sintético baseado na distribuição Zipf.

Os itens apresentam frequências desiguais, com alguns itens mais frequentes e outros menos frequentes.

### Crescimento dos datasets

Os experimentos utilizam prefixos dos datasets completos para aumentar gradualmente o volume de transações, mantendo a mesma base de dados para os dois algoritmos.

## 11. Ambiente experimental

### Hardware

| Componente | Especificação |
|---|---|
| Processador | AMD Ryzen 7 5700X |
| Núcleos físicos | 8 |
| Processadores lógicos | 16 |
| Memória RAM | 32 GB |
| Sistema operacional | Windows 11 Pro, 64 bits |

### Software

| Software | Versão |
|---|---|
| OpenJDK Microsoft | 17.0.21.1 LTS |
| Apache Maven | 3.10.2 |
| Python | 3.13.14 |
| Git | 2.56.1 |
| Visual Studio Code | 1.149.0 |

Embora o processador disponibilize 16 processadores lógicos, o benchmark comparativo foi realizado utilizando quatro threads para ambos os algoritmos.

## 12. Validação dos algoritmos

### 12.1. Validação inicial do Apriori

A implementação do Apriori foi inicialmente validada utilizando um dataset manual com cinco transações:

```text
1 2 3
1 2
2 3
1 2 3 4
2 4
```

Foram utilizados os seguintes parâmetros:

- Suporte mínimo: 0,4.
- Confiança mínima: 0,5.
- Contagem mínima: 2.

Resultados esperados e obtidos:

| Indicador | Resultado |
|---|---:|
| Transações | 5 |
| Itemsets frequentes | 9 |
| Regras de associação | 12 |

Também foram realizadas comparações entre execuções do Apriori com uma e quatro threads, incluindo os datasets sintéticos.

Os arquivos de saída apresentaram resultados idênticos nas configurações testadas.

### 12.2. Validação comparativa final

Após a integração do FP-Growth, ambos os algoritmos foram executados nos dois datasets completos.

Parâmetros:

- 150.000 transações por dataset.
- Suporte mínimo de 0,005.
- Confiança mínima de 0,5.
- Quatro threads.
- Contagem mínima de suporte igual a 750.

Resultados:

| Dataset | Itemsets Apriori | Itemsets FP-Growth | Regras Apriori | Regras FP-Growth |
|---|---:|---:|---:|---:|
| DS1 | 3.126 | 3.126 | 28.651 | 28.651 |
| DS2 | 3.328 | 3.328 | 2.555 | 2.555 |

### 12.3. Comparação dos arquivos de saída

Execução dos algoritmos no DS1:

```powershell
java -Xmx2g -jar target/regras-associacao-1.0.jar minerar --data datasets/ds1.txt --algo todos --n 150000 --support 0.005 --confidence 0.5 --threads 4 --out out/final_ds1
```

Execução dos algoritmos no DS2:

```powershell
java -Xmx2g -jar target/regras-associacao-1.0.jar minerar --data datasets/ds2.txt --algo todos --n 150000 --support 0.005 --confidence 0.5 --threads 4 --out out/final_ds2
```

Comparação binária dos arquivos CSV:

```powershell
fc.exe /b out\final_ds1\apriori_itemsets.csv out\final_ds1\fpgrowth_itemsets.csv
fc.exe /b out\final_ds1\apriori_regras.csv out\final_ds1\fpgrowth_regras.csv
fc.exe /b out\final_ds2\apriori_itemsets.csv out\final_ds2\fpgrowth_itemsets.csv
fc.exe /b out\final_ds2\apriori_regras.csv out\final_ds2\fpgrowth_regras.csv
```

Resultado obtido nas quatro comparações:

```text
FC: nenhuma diferença encontrada
```

Os arquivos produzidos pelo Apriori e pelo FP-Growth foram idênticos nos dois datasets completos testados.

Além disso, durante o benchmark comparativo, ambos os algoritmos apresentaram as mesmas quantidades de itemsets e regras de associação em todos os tamanhos avaliados.


### 12.4. Validações comparativas complementares

Além das comparações realizadas nos datasets completos, foram executados testes adicionais utilizando diferentes volumes de transações e diferentes valores de suporte mínimo.

| Dataset | Transações | Suporte mínimo | Confiança | Threads | Resultado |
|---|---:|---:|---:|---:|---|
| DS1 | 20.000 | 0,01 | 0,5 | 4 | Arquivos idênticos |
| DS1 | 50.000 | 0,005 | 0,5 | 4 | Arquivos idênticos |
| DS1 | 150.000 | 0,002 | 0,5 | 4 | Arquivos idênticos |
| DS2 | 20.000 | 0,01 | 0,5 | 4 | Arquivos idênticos |
| DS2 | 50.000 | 0,005 | 0,5 | 4 | Arquivos idênticos |
| DS2 | 150.000 | 0,002 | 0,5 | 4 | Arquivos idênticos |

Para cada cenário, foram comparados os arquivos de itemsets frequentes e regras de associação produzidos pelo Apriori e pelo FP-Growth.

As 12 comparações binárias foram concluídas sem diferenças.

### 12.5. Validação da consistência do FP-Growth paralelo

Foram realizadas execuções do FP-Growth utilizando uma e quatro threads, com o objetivo de verificar se a configuração de paralelismo altera os resultados produzidos.

Parâmetros utilizados:

- 20.000 transações por dataset.
- Suporte mínimo de 0,01 (1%).
- Confiança mínima de 0,5 (50%).
- Contagem mínima de suporte igual a 200.
- Execuções com uma e quatro threads.

| Dataset | Threads | Itemsets frequentes | Regras de associação |
|---|---:|---:|---:|
| DS1 | 1 | 659 | 940 |
| DS1 | 4 | 659 | 940 |
| DS2 | 1 | 1.198 | 902 |
| DS2 | 4 | 1.198 | 902 |

Os arquivos de itemsets e regras foram comparados utilizando o comando `fc.exe /b`.

As quatro comparações foram concluídas sem diferenças.

### 12.6. Conclusão das validações

Os testes realizados demonstraram a equivalência das saídas produzidas pelo Apriori e pelo FP-Growth nos cenários avaliados.

Também foi verificada a consistência dos resultados de ambos os algoritmos quando executados com uma e quatro threads.

As validações fornecem evidências experimentais da corretude das implementações nos cenários testados, embora não constituam uma prova formal de corretude para todas as entradas possíveis.

Os testes de validação foram realizados separadamente do benchmark oficial e não integram as 160 medições utilizadas na análise de escalabilidade.

## 13. Metodologia de escalabilidade

Os experimentos foram realizados na mesma máquina e utilizando condições equivalentes para os dois algoritmos.

### Configuração experimental

| Parâmetro | Valor |
|---|---|
| Algoritmos | Apriori e FP-Growth |
| Datasets | DS1 e DS2 |
| Threads | 4 |
| Memória máxima da JVM | 2 GB |
| Suporte mínimo | 0,005 (0,5%) |
| Confiança mínima | 0,5 (50%) |
| Repetições por cenário | 5 |
| Aquecimentos por combinação de algoritmo e dataset | 2 |
| Semente dos datasets | 42 |
| Consolidação dos resultados | Mediana |

### Tamanhos utilizados

- 10.000 transações.
- 30.000 transações.
- 50.000 transações.
- 70.000 transações.
- 90.000 transações.
- 110.000 transações.
- 130.000 transações.
- 150.000 transações.

### Quantidade de medições

Foram realizadas:

- 2 algoritmos.
- 2 datasets.
- 8 tamanhos por dataset.
- 5 repetições por cenário.

Total:

```text
2 × 2 × 8 × 5 = 160 medições
```

As 160 medições não incluem as execuções de aquecimento da JVM.

Cada combinação de algoritmo e dataset utiliza uma nova JVM.

O tempo medido considera a mineração de itemsets e a geração das regras de associação, excluindo a leitura do dataset, a criação do pool de threads e a gravação dos resultados.

Os tempos de mineração, geração de regras e execução total são registrados separadamente.

A mediana de cada métrica é calculada a partir das cinco repetições.

## 14. Reprodução do benchmark

### 14.1. Instalar as dependências Python

```powershell
python -m pip install pandas matplotlib
```

### 14.2. Executar somente o Apriori

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\run_bench.ps1 -Algoritmo apriori -OutputDir results/teste_apriori
```

### 16.3. Executar somente o FP-Growth

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\run_bench.ps1 -Algoritmo fpgrowth -OutputDir results/teste_fpgrowth
```

### 14.4. Executar o benchmark comparativo

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\run_bench.ps1 -Algoritmo todos -OutputDir results/reproducao
```

O diretório separado `results/reproducao` permite reproduzir os experimentos sem substituir os resultados oficiais versionados no repositório.

O script realiza automaticamente:

1. Compilação do projeto.
2. Verificação dos datasets.
3. Geração dos datasets, quando necessário.
4. Verificação da quantidade de transações.
5. Backup de resultados anteriores no diretório escolhido.
6. Execução dos algoritmos.
7. Validação da quantidade de medições.
8. Consolidação dos resultados.
9. Geração dos gráficos de escalabilidade.

### 14.5. Gerar novamente os gráficos oficiais

```powershell
python scripts/plot.py results/tempos.csv results
```

## 15. Resultados experimentais

O benchmark comparativo definitivo foi executado em 03 de dezembro de 2026.

### 15.1. Tempo total de execução

Mediana do tempo total, em milissegundos:

| Transações | Apriori DS1 | FP-Growth DS1 | Apriori DS2 | FP-Growth DS2 |
|---:|---:|---:|---:|---:|
| 10.000 | 51,559 | 10,824 | 22,709 | 8,250 |
| 30.000 | 67,994 | 38,347 | 44,043 | 19,661 |
| 50.000 | 90,586 | 78,948 | 67,423 | 58,276 |
| 70.000 | 128,389 | 102,937 | 93,607 | 79,825 |
| 90.000 | 150,023 | 149,581 | 114,280 | 97,734 |
| 110.000 | 154,233 | 138,157 | 138,367 | 126,745 |
| 130.000 | 174,474 | 153,825 | 177,344 | 144,043 |
| 150.000 | 214,291 | 226,104 | 197,890 | 185,151 |

### 15.2. Tempo de mineração dos itemsets

Mediana do tempo exclusivo da mineração, em milissegundos:

| Transações | Apriori DS1 | FP-Growth DS1 | Apriori DS2 | FP-Growth DS2 |
|---:|---:|---:|---:|---:|
| 10.000 | 50,064 | 7,151 | 21,777 | 7,194 |
| 30.000 | 66,561 | 31,860 | 43,241 | 17,657 |
| 50.000 | 88,751 | 77,651 | 66,461 | 52,542 |
| 70.000 | 126,959 | 101,223 | 92,782 | 78,881 |
| 90.000 | 148,903 | 147,525 | 113,620 | 97,102 |
| 110.000 | 152,755 | 136,900 | 137,361 | 125,889 |
| 130.000 | 173,123 | 152,868 | 176,452 | 143,162 |
| 150.000 | 213,111 | 224,543 | 197,211 | 184,444 |

Como as medianas são calculadas separadamente para cada métrica, a soma da mediana do tempo de mineração e da mediana do tempo de geração de regras não necessariamente corresponde à mediana do tempo total.

### 15.3. Escalabilidade no DS1 — Tempo total

![Escalabilidade DS1 - Tempo total](results/escalabilidade_ds1_total.png)

### 15.4. Escalabilidade no DS2 — Tempo total

![Escalabilidade DS2 - Tempo total](results/escalabilidade_ds2_total.png)

### 15.5. Escalabilidade no DS1 — Mineração de itemsets

![Escalabilidade DS1 - Itemsets](results/escalabilidade_ds1_itemsets.png)

### 15.6. Escalabilidade no DS2 — Mineração de itemsets

![Escalabilidade DS2 - Itemsets](results/escalabilidade_ds2_itemsets.png)

### 15.7. Arquivos experimentais

- [Resultados brutos — 160 medições](results/tempos.csv)
- [Resultados consolidados — 32 registros](results/tempos_mediana.csv)
- [Resultados preliminares do Apriori](results/preliminar/tempos_apriori.csv)

## 16. Discussão dos resultados

### 16.1. Comportamento geral

O FP-Growth apresentou menores medianas de tempo total em 15 dos 16 cenários avaliados.

A maior vantagem observada ocorreu no DS1 com 10.000 transações.

Nesse cenário, o Apriori apresentou tempo total de 51,559 ms, enquanto o FP-Growth apresentou 10,824 ms.

A razão entre os tempos foi de aproximadamente 4,76.

### 16.2. Dataset DS1 — Quest

O FP-Growth apresentou menores medianas de tempo total em sete dos oito tamanhos avaliados.

Entretanto, a diferença de desempenho entre os algoritmos diminuiu em determinados tamanhos.

Com 90.000 transações, os tempos foram praticamente equivalentes:

- Apriori: 150,023 ms.
- FP-Growth: 149,581 ms.

Com 150.000 transações, o Apriori apresentou uma mediana menor:

- Apriori: 214,291 ms.
- FP-Growth: 226,104 ms.

Nesse cenário, o tempo total do Apriori foi aproximadamente 5,22% menor em relação ao FP-Growth.

A estratégia de contagem paralela utilizando uma árvore de prefixos e vetores privados pode contribuir para o desempenho competitivo do Apriori.

Por outro lado, a construção e a fusão das árvores parciais do FP-Growth podem introduzir custos adicionais.

Essas possíveis explicações constituem hipóteses, pois os tempos individuais dessas operações não foram medidos separadamente.

### 16.3. Dataset DS2 — Zipf

O FP-Growth apresentou menores medianas de tempo total em todos os tamanhos avaliados.

Com 150.000 transações, foram obtidos:

- Apriori: 197,890 ms.
- FP-Growth: 185,151 ms.

Nesse cenário, o FP-Growth apresentou uma mediana aproximadamente 6,44% menor em relação ao Apriori.

A distribuição das frequências dos itens pode influenciar a capacidade de compartilhamento de prefixos e os custos associados à mineração.

### 16.4. Mineração de itemsets

A mineração dos itemsets representou a maior parte do tempo total de execução nas configurações avaliadas.

A geração das regras apresentou tempos relativamente pequenos em comparação com a mineração.

Isso indica que as diferenças de desempenho observadas estão relacionadas principalmente às implementações responsáveis pela identificação dos conjuntos frequentes.

### 16.5. Escalabilidade

Os resultados apresentam uma tendência geral de crescimento do tempo de execução conforme aumenta o número de transações.

Entretanto, o crescimento não é necessariamente uniforme ou monotônico em todos os cenários.

O desempenho observado depende de fatores como:

- Distribuição dos itens.
- Quantidade de padrões frequentes.
- Suporte mínimo.
- Organização das estruturas de dados.
- Custos de criação e sincronização das tarefas.
- Comportamento da JVM.
- Alocação e gerenciamento de memória.

Os resultados comparam a escalabilidade em relação ao volume de dados, mantendo o número de threads fixo.

Não foi realizada uma avaliação sistemática do speedup paralelo ou da eficiência em função do número de threads.

Também não foram realizados testes de significância estatística. Portanto, diferenças pequenas entre medianas devem ser interpretadas com cautela.

## 17. Limitações e trabalhos futuros

### Limitações

- Utilização de apenas dois datasets sintéticos.
- Utilização de um único suporte mínimo no benchmark definitivo.
- Utilização de uma única configuração de quatro threads.
- Geração e poda sequencial dos candidatos no Apriori.
- Custos de construção e fusão das árvores no FP-Growth.
- Ausência de medições específicas de consumo de memória.
- Ausência de testes de significância estatística.
- Dependência das características do ambiente experimental.

### Trabalhos futuros

- Avaliar diferentes quantidades de threads.
- Calcular speedup e eficiência paralela.
- Comparar diferentes valores de suporte mínimo.
- Utilizar datasets reais.
- Avaliar volumes maiores de transações.
- Medir o consumo de memória dos algoritmos.
- Investigar a paralelização da geração de candidatos do Apriori.
- Investigar otimizações na construção e fusão das FP-Trees.
- Avaliar o impacto dos limites de granularidade das tarefas.

## 18. Conclusão

O projeto implementou e comparou versões paralelas dos algoritmos Apriori e FP-Growth utilizando Java e o framework ForkJoin.

As implementações foram integradas a um núcleo compartilhado, permitindo a utilização dos mesmos parâmetros, datasets, componentes de geração de regras e formatos de saída.

A validação experimental demonstrou que os algoritmos produziram arquivos idênticos de itemsets frequentes e regras de associação nos dois datasets completos testados.

O benchmark comparativo foi composto por 160 medições, considerando diferentes volumes de transações e condições equivalentes de execução.

O FP-Growth apresentou menores medianas de tempo total na maioria dos cenários.

Entretanto, o Apriori apresentou desempenho competitivo e obteve menor mediana no DS1 com 150.000 transações.

Conclui-se que o desempenho depende não apenas das características teóricas dos algoritmos, mas também das estratégias de implementação, das estruturas de dados, da distribuição das transações e dos custos associados ao paralelismo.

Os resultados obtidos são específicos das implementações e das condições experimentais avaliadas.

20. Declaração de uso de inteligência artificial

Ferramentas de inteligência artificial foram utilizadas durante o desenvolvimento, a preparação dos experimentos e a elaboração da documentação.

A utilização é declarada de maneira explícita para garantir a transparência sobre as contribuições das ferramentas.

| Arquivo ou componente | Ferramenta | Finalidade |
|---|---|---|
| `src/main/java/assoc/Main.java` | Auxílio na implementação dos comandos de geração, mineração e benchmark. |
| `scripts/run_bench.ps1` | Geração, parametrização e revisão do script de automação dos experimentos. |
| `scripts/plot.py` | Auxílio no tratamento dos resultados e na geração dos gráficos. |
| `README.md` | Elaboração e organização da documentação técnica e experimental. |
| Procedimentos de validação e experimentação | Orientação dos testes, organização dos procedimentos e interpretação dos resultados. |

## 21. Repositório

https://github.com/EduardoPBarbosa/Scalable-Computing-Project

---

Universidade Estadual de Londrina — UEL

Computação Escalável — 2026
