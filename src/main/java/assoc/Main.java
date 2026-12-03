package assoc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ForkJoinPool;

import assoc.core.AssociationMiner;
import assoc.core.MinerRegistry;
import assoc.core.MiningPipeline;
import assoc.core.MiningResult;
import assoc.core.TransactionDB;
import assoc.data.DatasetGenerator;
import assoc.data.DatasetLoader;
import assoc.data.ResultWriter;

/**
 * Ponto de entrada. Três comandos:
 *   gerar   - cria os dois datasets sintéticos (uma vez, no tamanho máximo)
 *   minerar - roda um ou mais algoritmos uma vez e (opcional) grava os resultados
 *   bench   - teste de escalabilidade: vários tamanhos, repetições, CSV de tempos
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            usage();
            return;
        }
        Map<String, String> opt = parse(args);
        switch (args[0]) {
            case "gerar" -> gerar(opt);
            case "minerar" -> minerar(opt);
            case "bench" -> bench(opt);
            default -> usage();
        }
    }

    // gerar
    private static void gerar(Map<String, String> opt) throws IOException {
        Path dir = Path.of(opt.getOrDefault("dir", "datasets"));
        int n = Integer.parseInt(opt.getOrDefault("n", "150000"));
        long seed = Long.parseLong(opt.getOrDefault("seed", "42"));
        DatasetGenerator.write(DatasetGenerator.quest(n, seed), dir.resolve("ds1.txt"));
        DatasetGenerator.write(DatasetGenerator.zipf(n, seed), dir.resolve("ds2.txt"));
        System.out.println("Gerados " + n + " transacoes em " + dir.resolve("ds1.txt") + " e " + dir.resolve("ds2.txt"));
    }

    // minerar
    private static void minerar(Map<String, String> opt) throws IOException {
        Path data = Path.of(require(opt, "data"));
        int n = Integer.parseInt(opt.getOrDefault("n", String.valueOf(Integer.MAX_VALUE)));
        double support = Double.parseDouble(opt.getOrDefault("support", "0.01"));
        double confidence = Double.parseDouble(opt.getOrDefault("confidence", "0.5"));
        int threads = threads(opt);
        Path out = opt.containsKey("out") ? Path.of(opt.get("out")) : null;

        TransactionDB db = DatasetLoader.load(data, n);          // leitura fora da medição
        ForkJoinPool pool = new ForkJoinPool(threads);
        try {
            for (AssociationMiner miner : MinerRegistry.createAll(opt.getOrDefault("algo", "todos"))) {
                MiningResult r = MiningPipeline.run(miner, db, support, confidence, pool);
                System.out.printf(Locale.US,
                        "%-10s n=%d minCount=%d itemsets=%d regras=%d | itemsets %.1f ms | regras %.1f ms | total %.1f ms%n",
                        r.algorithm, r.numTransactions, r.minCount, r.itemsets.size(), r.rules.size(),
                        r.itemsetMillis(), r.ruleMillis(), r.totalMillis());
                if (out != null) {                               // gravação depois da medição
                    ResultWriter.writeItemsets(r, db, out.resolve(r.algorithm + "_itemsets.csv"));
                    ResultWriter.writeRules(r, db, out.resolve(r.algorithm + "_regras.csv"));
                }
            }
        } finally {
            pool.shutdown();
        }
    }

    // bench
    private static void bench(Map<String, String> opt) throws IOException {
        Path data = Path.of(require(opt, "data"));
        String label = opt.getOrDefault("label", data.getFileName().toString());
        String algo = require(opt, "algo");
        double support = Double.parseDouble(opt.getOrDefault("support", "0.01"));
        double confidence = Double.parseDouble(opt.getOrDefault("confidence", "0.5"));
        int threads = threads(opt);
        int reps = Integer.parseInt(opt.getOrDefault("reps", "5"));
        int warmup = Integer.parseInt(opt.getOrDefault("warmup", "2"));
        Path csv = Path.of(opt.getOrDefault("csv", "results/tempos.csv"));
        int[] sizes = Arrays.stream(opt.getOrDefault("sizes",
                        "10000,20000,30000,40000,50000,60000,70000,80000,90000,100000,110000,120000,130000,140000,150000")
                .split(",")).mapToInt(s -> Integer.parseInt(s.trim())).toArray();
        int max = Arrays.stream(sizes).max().orElseThrow();

        TransactionDB full = DatasetLoader.load(data, max);      // leitura única, fora da medição
        AssociationMiner miner = MinerRegistry.create(algo);
        ForkJoinPool pool = new ForkJoinPool(threads);

        List<String> rows = new ArrayList<>();
        try {
            TransactionDB mid = full.prefix(sizes[sizes.length / 2]);
            for (int i = 0; i < warmup; i++) MiningPipeline.run(miner, mid, support, confidence, pool);

            for (int n : sizes) {
                TransactionDB db = full.prefix(n);
                for (int rep = 1; rep <= reps; rep++) {
                    System.gc();
                    MiningResult r = MiningPipeline.run(miner, db, support, confidence, pool);
                    rows.add(String.format(Locale.US, "%s,%s,%d,%d,%d,%s,%s,%d,%d,%d,%.3f,%.3f,%.3f",
                            label, r.algorithm, n, threads, rep, support, confidence, r.minCount,
                            r.itemsets.size(), r.rules.size(), r.itemsetMillis(), r.ruleMillis(), r.totalMillis()));
                    System.out.println(rows.get(rows.size() - 1));
                }
            }
        } finally {
            pool.shutdown();
        }
        append(csv, rows);
    }

    // utilitários
    private static void append(Path csv, List<String> rows) throws IOException {
        if (csv.toAbsolutePath().getParent() != null) Files.createDirectories(csv.toAbsolutePath().getParent());
        boolean novo = !Files.exists(csv) || Files.size(csv) == 0;
        StringBuilder sb = new StringBuilder();
        if (novo) sb.append("dataset,algoritmo,n,threads,rep,support,confidence,min_count,itemsets,regras,itemset_ms,regra_ms,total_ms\n");
        for (String row : rows) sb.append(row).append('\n');
        Files.writeString(csv, sb.toString(), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    private static int threads(Map<String, String> opt) {
        return Integer.parseInt(opt.getOrDefault("threads", String.valueOf(Runtime.getRuntime().availableProcessors())));
    }

    private static String require(Map<String, String> opt, String key) {
        String v = opt.get(key);
        if (v == null) throw new IllegalArgumentException("Falta o argumento --" + key);
        return v;
    }

    private static Map<String, String> parse(String[] args) {
        Map<String, String> m = new HashMap<>();
        for (int i = 1; i + 1 < args.length; i += 2) {
            if (!args[i].startsWith("--")) throw new IllegalArgumentException("Argumento invalido: " + args[i]);
            m.put(args[i].substring(2), args[i + 1]);
        }
        return m;
    }

    private static void usage() {
        System.out.println("""
                Uso:
                  gerar   [--dir datasets] [--n 150000] [--seed 42]
                  minerar --data ARQ [--algo apriori|fpgrowth|todos] [--n N] [--support 0.01]
                          [--confidence 0.5] [--threads T] [--out DIR]
                  bench   --data ARQ --algo apriori|fpgrowth --label ds1 [--sizes 10000,20000,...]
                          [--reps 5] [--warmup 2] [--threads T] [--support 0.01] [--confidence 0.5]
                          [--csv results/tempos.csv]
                """);
    }
}