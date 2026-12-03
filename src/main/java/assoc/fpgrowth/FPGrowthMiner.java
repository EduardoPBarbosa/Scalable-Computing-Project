package assoc.fpgrowth;
 
import assoc.core.AssociationMiner;
import assoc.core.ItemCounter;
import assoc.core.ItemSet;
import assoc.core.Parallel;
import assoc.core.TransactionDB;
 
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;
 
/**
 * FP-Growth paralelo com ForkJoin.
 * 1. Contagem dos itens (dados)      -> ItemCounter, já pronto no core
 * 2. Construção da FP-tree (dados)   -> árvores parciais por bloco, fundidas no join
 * 3. Mineração (tarefas)             -> uma tarefa por item; work-stealing equilibra
 */
public final class FPGrowthMiner implements AssociationMiner {
 
    private static final int FORK_MIN_NODES = 1_000;   // abaixo disso, minera sem criar tarefas
 
    @Override
    public String name() {
        return "fpgrowth";
    }
 
    @Override
    public Map<ItemSet, Integer> mine(TransactionDB db, int minCount, ForkJoinPool pool) {
        //Etapa 1: frequência de cada item
        int[] itemCounts = ItemCounter.count(db, pool);
 
        int numFrequent = 0;
        for (int c : itemCounts) if (c >= minCount) numFrequent++;
        if (numFrequent == 0) return new HashMap<>();
 
        // Itens frequentes do mais para o menos frequente (desempate pelo id: resultado fixo).
        Integer[] order = new Integer[numFrequent];
        for (int item = 0, i = 0; item < itemCounts.length; item++) {
            if (itemCounts[item] >= minCount) order[i++] = item;
        }
        Arrays.sort(order, (a, b) -> itemCounts[a] != itemCounts[b]
                ? Integer.compare(itemCounts[b], itemCounts[a])
                : Integer.compare(a, b));
 
        int[] itemIds = new int[numFrequent];        // rank -> id original
        int[] rankOf = new int[itemCounts.length];   // id original -> rank (-1 = infrequente)
        Arrays.fill(rankOf, -1);
        for (int rank = 0; rank < numFrequent; rank++) {
            itemIds[rank] = order[rank];
            rankOf[order[rank]] = rank;
        }
 
        // Etapa 2: árvores parciais por bloco de transações, fundidas no join
        int[][] tx = db.transactions();
        int threshold = Parallel.threshold(tx.length, pool, 4, 2_000);
        FPTree tree = pool.invoke(new BuildTask(tx, 0, tx.length, rankOf, itemIds, threshold));
        tree.rebuildHeader();
 
        // Etapa 3: mineração (uma ItemTask por item)
        return pool.invoke(new MineTask(tree, new int[0], minCount));
    }
 
    // ------------------------------------------------------------------ construção
 
    /** Constrói a FP-tree de tx[lo..hi-1]; divide o bloco ao meio e funde as duas árvores no join. */
    private static final class BuildTask extends RecursiveTask<FPTree> {
        private final int[][] tx;
        private final int lo, hi, threshold;
        private final int[] rankOf, itemIds;
 
        BuildTask(int[][] tx, int lo, int hi, int[] rankOf, int[] itemIds, int threshold) {
            this.tx = tx;
            this.lo = lo;
            this.hi = hi;
            this.rankOf = rankOf;
            this.itemIds = itemIds;
            this.threshold = threshold;
        }
 
        @Override
        protected FPTree compute() {
            if (hi - lo <= threshold) {
                FPTree tree = new FPTree(itemIds, false);
                int[] buf = new int[16];
                for (int t = lo; t < hi; t++) {
                    int[] items = tx[t];
                    if (buf.length < items.length) buf = new int[items.length];
                    int len = 0;
                    for (int item : items) {
                        int r = rankOf[item];
                        if (r >= 0) buf[len++] = r;      // descarta itens infrequentes
                    }
                    Arrays.sort(buf, 0, len);            // rank 0 = mais frequente vem primeiro
                    int w = 0;                           // remove repetições (por segurança)
                    for (int j = 0; j < len; j++) {
                        if (w == 0 || buf[j] != buf[w - 1]) buf[w++] = buf[j];
                    }
                    tree.insert(buf, 0, w, 1);
                }
                return tree;
            }
            int mid = (lo + hi) >>> 1;
            BuildTask left = new BuildTask(tx, lo, mid, rankOf, itemIds, threshold);
            BuildTask right = new BuildTask(tx, mid, hi, rankOf, itemIds, threshold);
            left.fork();
            FPTree r = right.compute();
            FPTree l = left.join();
            l.absorb(r);
            return l;
        }
    }
 
    // ------------------------------------------------------------------ mineração
 
    /** Minera uma árvore: uma ItemTask por item (ou sequencial, se a árvore for pequena). */
    private static final class MineTask extends RecursiveTask<Map<ItemSet, Integer>> {
        private final FPTree tree;
        private final int[] prefix;     // ids originais já escolhidos (sufixo do itemset)
        private final int minCount;
 
        MineTask(FPTree tree, int[] prefix, int minCount) {
            this.tree = tree;
            this.prefix = prefix;
            this.minCount = minCount;
        }
 
        @Override
        protected Map<ItemSet, Integer> compute() {
            if (tree.nodeCount < FORK_MIN_NODES) {
                Map<ItemSet, Integer> out = new HashMap<>();
                mineSequential(tree, prefix, minCount, out);
                return out;
            }
            int n = tree.numItems();
            ItemTask[] tasks = new ItemTask[n];
            for (int i = 0; i < n - 1; i++) {
                tasks[i] = new ItemTask(tree, i, prefix, minCount);
                tasks[i].fork();
            }
            tasks[n - 1] = new ItemTask(tree, n - 1, prefix, minCount);
            Map<ItemSet, Integer> result = tasks[n - 1].compute();   // última roda nesta thread
            for (int i = 0; i < n - 1; i++) {
                result = merge(result, tasks[i].join());
            }
            return result;
        }
    }
 
    /** Itemset do item (prefixo + item) e, recursivamente, tudo que sai da sua árvore condicional. */
    private static final class ItemTask extends RecursiveTask<Map<ItemSet, Integer>> {
        private final FPTree tree;
        private final int item;
        private final int[] prefix;
        private final int minCount;
 
        ItemTask(FPTree tree, int item, int[] prefix, int minCount) {
            this.tree = tree;
            this.item = item;
            this.prefix = prefix;
            this.minCount = minCount;
        }
 
        @Override
        protected Map<ItemSet, Integer> compute() {
            Expansion e = expand(tree, item, minCount);
            Map<ItemSet, Integer> out = new HashMap<>();
            if (e.support < minCount) return out;
 
            int[] newPrefix = Arrays.copyOf(prefix, prefix.length + 1);
            newPrefix[prefix.length] = tree.itemIds[item];
            out.put(ItemSet.of(newPrefix), e.support);
 
            if (e.cond != null) {
                Map<ItemSet, Integer> sub = new MineTask(e.cond, newPrefix, minCount).invoke();
                out = merge(out, sub);
            }
            return out;
        }
    }
 
    /** Versão recursiva, sem criar tarefas, para árvores pequenas. */
    private static void mineSequential(FPTree tree, int[] prefix, int minCount, Map<ItemSet, Integer> out) {
        for (int item = 0; item < tree.numItems(); item++) {
            Expansion e = expand(tree, item, minCount);
            if (e.support < minCount) continue;
 
            int[] newPrefix = Arrays.copyOf(prefix, prefix.length + 1);
            newPrefix[prefix.length] = tree.itemIds[item];
            out.put(ItemSet.of(newPrefix), e.support);
 
            if (e.cond != null) mineSequential(e.cond, newPrefix, minCount, out);
        }
    }
 
    /** Resultado de expand: suporte do item e árvore condicional (null se não sobrar nenhum item). */
    private static final class Expansion {
        final int support;
        final FPTree cond;
 
        Expansion(int support, FPTree cond) {
            this.support = support;
            this.cond = cond;
        }
    }
 
    /**
     * Calcula o suporte do item e monta sua árvore condicional.
     * Os ancestrais de um nó sempre têm índice menor que o do item, então cabem em counts[item].
     */
    private static Expansion expand(FPTree tree, int item, int minCount) {
        FPNode[] nodes = tree.headerNodes(item);
        int size = tree.headerSize(item);
 
        // Passada 1: suporte do item e contagem dos itens no caminho até a raiz
        int support = 0;
        int[] counts = new int[item];
        for (int n = 0; n < size; n++) {
            FPNode node = nodes[n];
            support += node.count;
            for (FPNode p = node.parent; p != tree.root; p = p.parent) {
                counts[p.item] += node.count;
            }
        }
        if (support < minCount) return new Expansion(support, null);
 
        // Mantém só os itens frequentes; ordena por contagem desc. (desempate pelo índice)
        int k = 0;
        for (int c : counts) if (c >= minCount) k++;
        if (k == 0) return new Expansion(support, null);
 
        long[] keys = new long[k];
        int j = 0;
        for (int x = 0; x < item; x++) {
            if (counts[x] >= minCount) keys[j++] = ((long) (Integer.MAX_VALUE - counts[x]) << 32) | x;
        }
        Arrays.sort(keys);
 
        int[] newIndex = new int[item];     // índice antigo -> índice na árvore condicional (-1 = fora)
        Arrays.fill(newIndex, -1);
        int[] condIds = new int[k];
        for (int r = 0; r < k; r++) {
            int old = (int) (keys[r] & 0xFFFFFFFFL);
            newIndex[old] = r;
            condIds[r] = tree.itemIds[old];
        }
 
        // Passada 2: insere cada caminho (com o peso do nó) na árvore condicional
        FPTree cond = new FPTree(condIds, true);
        int[] buf = new int[k];
        for (int n = 0; n < size; n++) {
            FPNode node = nodes[n];
            int len = 0;
            for (FPNode p = node.parent; p != tree.root; p = p.parent) {
                int r = newIndex[p.item];
                if (r >= 0) buf[len++] = r;
            }
            Arrays.sort(buf, 0, len);
            cond.insert(buf, 0, len, node.count);
        }
        return new Expansion(support, cond);
    }
 
    /** Junta dois mapas aproveitando o maior (evita copiar o mapa grande). */
    private static Map<ItemSet, Integer> merge(Map<ItemSet, Integer> a, Map<ItemSet, Integer> b) {
        if (a.size() < b.size()) {
            Map<ItemSet, Integer> t = a;
            a = b;
            b = t;
        }
        a.putAll(b);
        return a;
    }
}
 