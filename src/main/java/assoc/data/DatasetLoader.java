package assoc.data;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringTokenizer;

import assoc.core.TransactionDB;

/**
 * Lê um dataset de transações para a memória.
 *
 *  Uma transação por linha, com os itens separados por espaço, tab,
 * vírgula ou ponto e vírgula. Linhas vazias e linhas começadas por '#' são
 * ignoradas. Os itens podem ser números ou nomes sem espaço.
 *
 */
public final class DatasetLoader {

    private DatasetLoader() {
    }

    public static TransactionDB load(Path file) throws IOException {
        return load(file, Integer.MAX_VALUE);
    }

    
    public static TransactionDB load(Path file, int maxTransactions) throws IOException {
        Map<String, Integer> dictionary = new HashMap<>();
        List<String> names = new ArrayList<>();
        List<int[]> transactions = new ArrayList<>();

        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            int[] buffer = new int[64];
            while (transactions.size() < maxTransactions && (line = reader.readLine()) != null) {
                if (line.isEmpty() || line.charAt(0) == '#') continue;
                StringTokenizer tokens = new StringTokenizer(line, " \t,;");
                int n = 0;
                while (tokens.hasMoreTokens()) {
                    String token = tokens.nextToken();
                    Integer id = dictionary.get(token);
                    if (id == null) {
                        id = names.size();
                        dictionary.put(token, id);
                        names.add(token);
                    }
                    if (n == buffer.length) buffer = Arrays.copyOf(buffer, n * 2);
                    buffer[n++] = id;
                }
                if (n == 0) continue;
                transactions.add(sortedUnique(buffer, n));
            }
        }
        return new TransactionDB(transactions.toArray(new int[0][]), names.toArray(new String[0]));
    }


    static int[] sortedUnique(int[] buffer, int n) {
        Arrays.sort(buffer, 0, n);
        int unique = 0;
        for (int i = 0; i < n; i++) {
            if (i == 0 || buffer[i] != buffer[i - 1]) buffer[unique++] = buffer[i];
        }
        return Arrays.copyOf(buffer, unique);
    }
}
