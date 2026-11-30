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
        throw new UnsupportedOperationException("TODO");
    }

    /** fundir outra árvore nesta (join da construção paralela). */
    void absorb(FPTree other) {
        throw new UnsupportedOperationException("TODO");
    }

    /** percorrer a árvore e montar header e nodeCount. */
    void rebuildHeader() {
        throw new UnsupportedOperationException("TODO");
    }

    /** adicionar o nó em header[node.item]. */
    private void addToHeader(FPNode node) {
        throw new UnsupportedOperationException("TODO");
    }
}