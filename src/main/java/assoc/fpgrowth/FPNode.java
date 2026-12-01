package assoc.fpgrowth;

/**
 * Nó da FP-tree.
 * 'item' é o índice do item dentro da árvore (0 = item mais frequente; -1 = raiz) e
 * 'count' é quantas transações passam por este nó. Os filhos ficam em um array ordenado
 * por item, o que permite busca binária e ocupa bem menos memória que um HashMap por nó.
 */
final class FPNode {

    private static final FPNode[] NO_CHILDREN = new FPNode[0];

    final int item;
    int count;
    FPNode parent;
    FPNode[] children = NO_CHILDREN;
    int numChildren;

    FPNode(int item, FPNode parent) {
        this.item = item;
        this.parent = parent;
    }

    int findChild(int childItem) {
        int lo = 0, hi = numChildren - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            int v = children[mid].item;
            if (v < childItem) lo = mid + 1;
            else if (v > childItem) hi = mid - 1;
            else return mid;
        }
        return -(lo + 1);
    }

    void addChildAt(int pos, FPNode child) {
        if (numChildren == children.length) {
            FPNode[] bigger = new FPNode[numChildren == 0 ? 2 : numChildren * 2];
            System.arraycopy(children, 0, bigger, 0, pos);
            System.arraycopy(children, pos, bigger, pos + 1, numChildren - pos);
            children = bigger;
        } else {
            System.arraycopy(children, pos, children, pos + 1, numChildren - pos);
        }
        children[pos] = child;
        numChildren++;
    }
}
