package assoc.data;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;

import assoc.core.TransactionDB;

/**
 * Gera os dois datasets sintéticos do trabalho, com distribuições diferentes.
 *
 * DS1 "quest": cestas montadas a partir de padrões embutidos, no estilo do gerador IBM
 *     Quest (Agrawal e Srikant, 1994), o gerador clássico dos artigos de Apriori e
 *     FP-Growth. Nenhum item domina (o mais popular aparece em cerca de 6% das cestas) e
 *     a estrutura vem dos padrões, itens do mesmo padrão aparecem juntos muito mais do
 *     que apareceriam por acaso. Resultado: itemsets frequentes longos (até 9 itens com
 *     suporte de 0,2%) e muitas regras fortes, com lift alto.
 *
 * DS2 "zipf": cada item da cesta é sorteado de forma independente, com popularidade em
 *     lei de potência (Zipf), poucos itens aparecem em quase toda cesta (o mais popular
 *     em cerca de 74% delas) e a maioria é rara. Resultado: os itemsets frequentes são
 *     combinações dos itens populares, mais curtos (até 6 itens com suporte de 0,2%), e
 *     as regras têm lift próximo de 1, porque não há associação real entre os itens.
 *
 */
public final class DatasetGenerator {

    //Parâmetros do DS1 
    static final int QUEST_ITEMS = 1_000;          // N itens distintos
    static final int QUEST_PATTERNS = 1_000;       // L padrões embutidos
    static final double QUEST_AVG_TX = 10;         // T tamanho médio da transação
    static final double QUEST_AVG_PATTERN = 4;     // I tamanho médio do padrão
    static final double QUEST_CORRELATION = 0.5;   // fração média de itens herdados do padrão anterior
    static final double QUEST_CORRUPTION_MEAN = 0.5;
    static final double QUEST_CORRUPTION_SD = 0.1;

    //Parâmetros do DS2 
    static final int ZIPF_ITEMS = 1_000;
    static final double ZIPF_EXPONENT = 1.0;       // popularidade do i-ésimo item proporcional a 1/i^s
    static final int ZIPF_MIN_TX = 4;              
    static final int ZIPF_MAX_TX = 16;

    private DatasetGenerator() {
    }


    public static int[][] quest(int numTransactions, long seed) {
        Random rnd = new Random(seed);

        int[][] patterns = new int[QUEST_PATTERNS][];
        double[] cumulativeWeight = new double[QUEST_PATTERNS];
        double[] corruption = new double[QUEST_PATTERNS];
        double totalWeight = 0;
        for (int p = 0; p < QUEST_PATTERNS; p++) {
            int size = Math.min(QUEST_ITEMS, 1 + poisson(rnd, QUEST_AVG_PATTERN - 1));
            int[] items = new int[size];
            int n = 0;
            if (p > 0) {
                // Parte dos itens vem do padrão anterior, para os padrões se sobreporem.
                double fraction = Math.min(1.0, exponential(rnd, QUEST_CORRELATION));
                int inherited = Math.min((int) Math.round(fraction * size), patterns[p - 1].length);
                int[] previous = patterns[p - 1].clone();
                shuffle(previous, rnd);
                for (int i = 0; i < inherited; i++) items[n++] = previous[i];
            }
            while (n < size) {
                int item = rnd.nextInt(QUEST_ITEMS);
                if (!contains(items, n, item)) items[n++] = item;
            }
            patterns[p] = items;
            totalWeight += exponential(rnd, 1.0);          
            cumulativeWeight[p] = totalWeight;
            corruption[p] = clamp(QUEST_CORRUPTION_MEAN + QUEST_CORRUPTION_SD * rnd.nextGaussian(), 0, 1);
        }

        int[][] transactions = new int[numTransactions][];
        int[] buffer = new int[256];
        for (int t = 0; t < numTransactions; t++) {
            int target = Math.min(buffer.length / 2, 1 + poisson(rnd, QUEST_AVG_TX - 1));
            int n = 0;
            while (n < target) {
                int p = pickWeighted(cumulativeWeight, totalWeight, rnd);
                int[] pattern = patterns[p].clone();
                int len = pattern.length;
                while (len > 0 && rnd.nextDouble() < corruption[p]) {
                    int drop = rnd.nextInt(len);            
                    pattern[drop] = pattern[--len];
                }
                
                if (n + len > target && rnd.nextBoolean()) break;
                for (int i = 0; i < len && n < buffer.length; i++) buffer[n++] = pattern[i];
            }
            if (n == 0) buffer[n++] = rnd.nextInt(QUEST_ITEMS);
            transactions[t] = DatasetLoader.sortedUnique(buffer, n);
        }
        return transactions;
    }

    // DS2 itens independentes com popularidade Zipf

    public static int[][] zipf(int numTransactions, long seed) {
        Random rnd = new Random(seed);

        double[] cumulative = new double[ZIPF_ITEMS];
        double total = 0;
        for (int i = 0; i < ZIPF_ITEMS; i++) {
            total += 1.0 / StrictMath.pow(i + 1, ZIPF_EXPONENT);
            cumulative[i] = total;
        }

        int[][] transactions = new int[numTransactions][];
        int[] buffer = new int[ZIPF_MAX_TX];
        for (int t = 0; t < numTransactions; t++) {
            int size = ZIPF_MIN_TX + rnd.nextInt(ZIPF_MAX_TX - ZIPF_MIN_TX + 1);
            int n = 0;
            while (n < size) {
                int item = pickWeighted(cumulative, total, rnd);
                if (!contains(buffer, n, item)) buffer[n++] = item;   // sem repetir item na cesta
            }
            transactions[t] = DatasetLoader.sortedUnique(buffer, n);
        }
        return transactions;
    }

    // Saída

    public static void write(int[][] transactions, Path file) throws IOException {
        if (file.getParent() != null) Files.createDirectories(file.getParent());
        try (BufferedWriter w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            StringBuilder line = new StringBuilder();
            for (int[] t : transactions) {
                line.setLength(0);
                for (int i = 0; i < t.length; i++) {
                    if (i > 0) line.append(' ');
                    line.append(t[i]);
                }
                line.append('\n');
                w.write(line.toString());
            }
        }
    }

    public static TransactionDB toDB(int[][] transactions, int numItems) {
        String[] names = new String[numItems];
        for (int i = 0; i < numItems; i++) names[i] = Integer.toString(i);
        return new TransactionDB(transactions, names);
    }

    // Sorteios

    private static int poisson(Random rnd, double mean) {
        double limit = StrictMath.exp(-mean);
        double product = rnd.nextDouble();
        int k = 0;
        while (product > limit) {
            product *= rnd.nextDouble();
            k++;
        }
        return k;
    }

    private static double exponential(Random rnd, double mean) {
        return -mean * StrictMath.log(1.0 - rnd.nextDouble());
    }

    private static int pickWeighted(double[] cumulative, double total, Random rnd) {
        int pos = Arrays.binarySearch(cumulative, rnd.nextDouble() * total);
        if (pos < 0) pos = -pos - 1;
        return Math.min(pos, cumulative.length - 1);
    }

    private static boolean contains(int[] array, int n, int value) {
        for (int i = 0; i < n; i++) if (array[i] == value) return true;
        return false;
    }

    private static void shuffle(int[] array, Random rnd) {
        for (int i = array.length - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            int tmp = array[i];
            array[i] = array[j];
            array[j] = tmp;
        }
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
