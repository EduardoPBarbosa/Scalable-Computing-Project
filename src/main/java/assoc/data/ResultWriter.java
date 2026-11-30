package assoc.data;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import assoc.core.AssociationRule;
import assoc.core.ItemSet;
import assoc.core.MiningResult;
import assoc.core.TransactionDB;

/**
 * Grava a saída de uma execução, no mesmo formato para qualquer algoritmo.
 *
 * As linhas são ordenadas antes de gravar. Assim, para a mesma entrada, o arquivo do
 * Apriori e o do FP-Growth saem idênticos byte a byte e podem ser comparados com um diff.
 * A gravação acontece depois da medição de tempo.
 */
public final class ResultWriter {

    private ResultWriter() {
    }


    public static void writeItemsets(MiningResult result, TransactionDB db, Path file) throws IOException {
        List<ItemSet> sets = new ArrayList<>(result.itemsets.keySet());
        Collections.sort(sets);
        createParent(file);
        try (BufferedWriter w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            w.write("itens;tamanho;suporte_abs;suporte\n");
            for (ItemSet s : sets) {
                int count = result.itemsets.get(s);
                w.write(String.format(Locale.US, "%s;%d;%d;%.6f%n",
                        names(s, db), s.size(), count, (double) count / result.numTransactions));
            }
        }
    }

    public static void writeRules(MiningResult result, TransactionDB db, Path file) throws IOException {
        List<AssociationRule> rules = new ArrayList<>(result.rules);
        Collections.sort(rules);
        createParent(file);
        try (BufferedWriter w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            w.write("antecedente;consequente;suporte_abs;suporte;confianca;lift\n");
            for (AssociationRule r : rules) {
                w.write(String.format(Locale.US, "%s;%s;%d;%.6f;%.6f;%.6f%n",
                        names(r.antecedent, db), names(r.consequent, db),
                        r.supportCount, r.support, r.confidence, r.lift));
            }
        }
    }

    private static String names(ItemSet set, TransactionDB db) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < set.size(); i++) {
            if (i > 0) sb.append(' ');
            sb.append(db.itemName(set.get(i)));
        }
        return sb.toString();
    }

    private static void createParent(Path file) throws IOException {
        if (file.toAbsolutePath().getParent() != null) Files.createDirectories(file.toAbsolutePath().getParent());
    }
}
