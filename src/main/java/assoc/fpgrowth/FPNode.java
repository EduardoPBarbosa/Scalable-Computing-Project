package assoc.fpgrowth;

/** Nó da FP-tree. item = índice local (0 = mais frequente, -1 = raiz). */
final class FPNode {

    final int item;
    int count;
    FPNode parent;
    FPNode[] children = new FPNode[0];   // ordenado por item
    int numChildren;

    FPNode(int item, FPNode parent) {
        this.item = item;
        this.parent = parent;
    }

    /** busca binária; se não achar, devolve -(posição de inserção) - 1. */
    int findChild(int childItem) {
        throw new UnsupportedOperationException("TODO");
    }

    /** inserir mantendo a ordem (dobrar o array se estiver cheio). */
    void addChildAt(int pos, FPNode child) {
        throw new UnsupportedOperationException("TODO");
    }
}