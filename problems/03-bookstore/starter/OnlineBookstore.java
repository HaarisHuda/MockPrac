/** OnlineBookstore — complete the TODO methods. */
public class OnlineBookstore extends BookCatalog {
    private BookOrder order;
    private int discountPercentage;

    public OnlineBookstore(BookOrder order) {
        this.order=order;
    }

    public BookOrder getOrder() {
        return order;
    }

    public void identifyDiscount() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: identifyDiscount");
    }

    public int checkStock() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: checkStock");
    }

    @Override
    public float findPrice(String title) {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: findPrice");
    }

    public void dispatchOrder() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: dispatchOrder");
    }
}
