package assoc.fpgrowth;

/** FP-tree. header[item] = todos os nós daquele item. itemIds[i] = id original. */
final class FPTree {

    final FPNode root = new FPNode(-1, null);
    final int[] itemIds;
    private final boolean trackHeader;   // false nas árvores parciais da construção paralela
    private FPNode[][] header;
    private int[] headerSize;
    int nodeCount;

    FPTree(int[] itemIds, boolean trackHeader) {
        this.itemIds = itemIds;
        this.trackHeader = trackHeader;
        if (trackHeader) {
            header = new FPNode[itemIds.length][];
            headerSize = new int[itemIds.length];
        }
    }

    int numItems() { return itemIds.length; }
    FPNode[] headerNodes(int item) { return header[item]; }
    int headerSize(int item) { return headerSize[item]; }

    /** inserir path[from..to-1] somando weight em cada nó. */
    void insert(int[] path, int from, int to, int weight) {
        FPNode node = root;
        for (int i = from; i < to; i++) {
            int item = path[i];
            int pos = node.findChild(item);
            FPNode child;
            if (pos >= 0) {
                child = node.children[pos];
            } else {
                child = new FPNode(item, node);
                node.addChildAt(-(pos + 1), child);   
                nodeCount++;
                if (trackHeader) addToHeader(child);
            }
            child.count += weight;
            node = child;
        }
    }

    /** fundir outra árvore nesta (join da construção paralela). */
    void absorb(FPTree other) {
         merge(root, other.root);
    }

    private void merge(FPNode into, FPNode from) {
        for (int i = 0; i < from.numChildren; i++) {
            FPNode c = from.children[i];
            int pos = into.findChild(c.item);
            if (pos >= 0) {
                FPNode existing = into.children[pos];
                existing.count += c.count;
                merge(existing, c);
            } else {
                c.parent = into;                     
                into.addChildAt(-(pos + 1), c);
                nodeCount += subtreeSize(c);
            }
        }
    }

    private static int subtreeSize(FPNode n) {
        int size = 1;
        for (int i = 0; i < n.numChildren; i++) size += subtreeSize(n.children[i]);
        return size;
    }

    /** percorrer a árvore e montar header e nodeCount. */
    void rebuildHeader() {
        if (header == null) {                          
            header = new FPNode[itemIds.length][];
            headerSize = new int[itemIds.length];
        } else {
            java.util.Arrays.fill(headerSize, 0);
        }
        nodeCount = 0;
 
        FPNode[] stack = new FPNode[64];
        int sp = 0;
        stack[sp++] = root;
        while (sp > 0) {
            FPNode n = stack[--sp];
            if (n != root) {
                addToHeader(n);
                nodeCount++;
            }
            if (sp + n.numChildren > stack.length) {
                stack = java.util.Arrays.copyOf(stack, Math.max(stack.length * 2, sp + n.numChildren));
            }
            for (int i = 0; i < n.numChildren; i++) stack[sp++] = n.children[i];
        }
    }

    /** adicionar o nó em header[node.item]. */
    private void addToHeader(FPNode node) {
       int item = node.item;
        FPNode[] list = header[item];
        int size = headerSize[item];
        if (list == null) {
            list = new FPNode[4];
            header[item] = list;
        } else if (size == list.length) {
            list = java.util.Arrays.copyOf(list, size * 2);
            header[item] = list;
        }
        list[size] = node;
        headerSize[item] = size + 1;
    }
}
 