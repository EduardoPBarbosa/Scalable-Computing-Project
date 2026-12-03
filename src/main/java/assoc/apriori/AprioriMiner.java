package assoc.apriori;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;

import assoc.core.AssociationMiner;
import assoc.core.ItemCounter;
import assoc.core.ItemSet;
import assoc.core.Parallel;
import assoc.core.TransactionDB;

/**
 * Apriori (Agrawal e Srikant, 1994) com contagem de suporte paralela.
 *
 * O algoritmo sobe um nível por vez. Em cada nível k:
 *   1. gera candidatos de tamanho k juntando dois frequentes de tamanho k-1 que
 *      compartilham os k-2 primeiros itens (junção);
 *   2. descarta candidatos que tenham algum subconjunto de tamanho k-1 não frequente
 *      (poda pela propriedade antimonótona);
 *   3. conta em quantas transações cada candidato aparece (passada sobre a base);
 *   4. mantém só os que atingem minCount e repete, até não sobrar candidato.
 *
 * Decomposição paralela: a geração de candidatos (passos 1 e 2) é sequencial, pois é
 * barata perto da contagem. A contagem (passo 3) divide as TRANSAÇÕES em faixas com
 * ForkJoin. Cada tarefa conta em um vetor próprio (sem compartilhar escrita, logo sem
 * sincronização) e os vetores são somados na junção, o mesmo padrão do ItemCounter.
 */
public class AprioriMiner implements AssociationMiner {

    @Override
    public String name() {
        return "apriori";
    }

    @Override
    public Map<ItemSet, Integer> mine(TransactionDB db, int minCount, ForkJoinPool pool) {
        Map<ItemSet, Integer> result = new HashMap<>();
        int[][] tx = db.transactions();

        // Nível 1: contagem de itens (já paralela, vem do núcleo compartilhado).
        int[] itemCounts = ItemCounter.count(db, pool);
        List<int[]> frequent = new ArrayList<>();      // frequentes do nível anterior, em ordem lexicográfica
        for (int item = 0; item < itemCounts.length; item++) {
            if (itemCounts[item] >= minCount) {
                int[] single = {item};
                frequent.add(single);
                result.put(ItemSet.ofSorted(single), itemCounts[item]);
            }
        }

        // Níveis 2, 3, ...
        for (int k = 2; frequent.size() >= 2; k++) {
            List<int[]> candidates = generateCandidates(frequent, k);
            if (candidates.isEmpty()) break;

            int[] counts = countSupports(tx, candidates, k, pool);

            List<int[]> next = new ArrayList<>();
            for (int i = 0; i < candidates.size(); i++) {
                if (counts[i] >= minCount) {
                    next.add(candidates.get(i));
                    result.put(ItemSet.ofSorted(candidates.get(i)), counts[i]);
                }
            }
            frequent = next;     // continua em ordem lexicográfica, pois os candidatos já saem ordenados
        }
        return result;
    }

    // Geração de candidatos (junção + poda)

    private static List<int[]> generateCandidates(List<int[]> prev, int k) {
        Set<ItemSet> prevSet = new HashSet<>();
        if (k > 2) {
            for (int[] s : prev) prevSet.add(ItemSet.ofSorted(s));
        }

        List<int[]> out = new ArrayList<>();
        int n = prev.size();
        for (int i = 0; i < n; i++) {
            int[] a = prev.get(i);
            for (int j = i + 1; j < n; j++) {
                int[] b = prev.get(j);
                if (!samePrefix(a, b, k - 2)) break;   // lista ordenada: o grupo de mesmo prefixo acabou
                int[] cand = Arrays.copyOf(a, k);
                cand[k - 1] = b[k - 2];                // a e b só diferem no último item
                if (k == 2 || allSubsetsFrequent(cand, prevSet)) out.add(cand);
            }
        }
        return out;
    }

    private static boolean samePrefix(int[] a, int[] b, int len) {
        for (int t = 0; t < len; t++) {
            if (a[t] != b[t]) return false;
        }
        return true;
    }

    /**
     * Poda. Os subconjuntos que omitem um dos dois últimos itens são os próprios pais
     * da junção (já frequentes), então só falta testar os que omitem os demais.
     */
    private static boolean allSubsetsFrequent(int[] cand, Set<ItemSet> prevSet) {
        int k = cand.length;
        for (int omit = 0; omit < k - 2; omit++) {
            int[] sub = new int[k - 1];
            int p = 0;
            for (int t = 0; t < k; t++) {
                if (t != omit) sub[p++] = cand[t];
            }
            if (!prevSet.contains(ItemSet.ofSorted(sub))) return false;
        }
        return true;
    }

    // Contagem de suporte (parte paralela)

    private static int[] countSupports(int[][] tx, List<int[]> candidates, int k, ForkJoinPool pool) {
        Node root = build(candidates, 0, candidates.size(), 0, k);
        int threshold = Parallel.threshold(tx.length, pool, 4, 2_000);
        return pool.invoke(new CountTask(tx, 0, tx.length, root, k, candidates.size(), threshold));
    }

    private static final class CountTask extends RecursiveTask<int[]> {
        private final int[][] tx;
        private final int lo, hi, k, numCandidates, threshold;
        private final Node root;       // árvore só de leitura, compartilhada por todas as tarefas

        CountTask(int[][] tx, int lo, int hi, Node root, int k, int numCandidates, int threshold) {
            this.tx = tx;
            this.lo = lo;
            this.hi = hi;
            this.root = root;
            this.k = k;
            this.numCandidates = numCandidates;
            this.threshold = threshold;
        }

        @Override
        protected int[] compute() {
            if (hi - lo <= threshold) {
                int[] counts = new int[numCandidates];             // vetor privado desta tarefa
                for (int i = lo; i < hi; i++) visit(root, tx[i], 0, 0, k, counts);
                return counts;
            }
            int mid = (lo + hi) >>> 1;
            CountTask left = new CountTask(tx, lo, mid, root, k, numCandidates, threshold);
            CountTask right = new CountTask(tx, mid, hi, root, k, numCandidates, threshold);
            left.fork();
            int[] r = right.compute();
            int[] l = left.join();
            for (int i = 0; i < numCandidates; i++) l[i] += r[i];
            return l;
        }
    }

    /**
     * Árvore de prefixos dos candidatos: cada caminho da raiz até a profundidade k é um
     * candidato. Permite contar todos os candidatos contidos em uma transação numa só
     * descida, sem testar candidato por candidato.
     */
    private static final class Node {
        int[] keys = new int[0];       // itens dos filhos, em ordem crescente
        Node[] kids = new Node[0];
        int id = -1;                   // só nas folhas: posição do candidato na lista
    }

    private static Node build(List<int[]> c, int lo, int hi, int depth, int k) {
        Node node = new Node();
        if (depth == k) {
            node.id = lo;              // candidatos são únicos: a faixa tem um só elemento
            return node;
        }
        int groups = 0;
        for (int i = lo; i < hi; i++) {
            if (i == lo || c.get(i)[depth] != c.get(i - 1)[depth]) groups++;
        }
        node.keys = new int[groups];
        node.kids = new Node[groups];
        int g = 0;
        int start = lo;
        for (int i = lo + 1; i <= hi; i++) {
            if (i == hi || c.get(i)[depth] != c.get(start)[depth]) {
                node.keys[g] = c.get(start)[depth];
                node.kids[g] = build(c, start, i, depth + 1, k);
                g++;
                start = i;
            }
        }
        return node;
    }

    /** Desce na árvore escolhendo, em ordem, itens da transação; ao chegar na folha, conta. */
    private static void visit(Node node, int[] t, int from, int depth, int k, int[] counts) {
        if (depth == k) {
            counts[node.id]++;
            return;
        }
        int last = t.length - (k - depth);      // depois disso não sobram itens suficientes
        for (int i = from; i <= last; i++) {
            int pos = Arrays.binarySearch(node.keys, t[i]);
            if (pos >= 0) visit(node.kids[pos], t, i + 1, depth + 1, k, counts);
        }
    }
}
