/** BookOrder — complete the TODO methods. */
public class BookOrder {
    private String title;
    private int quantity;
    private String paymentMode;
    private double orderPrice;
    private String trackingId = "NA";
    private static int counter = 1000;

    public BookOrder(String title, int quantity, String paymentMode) {
        this.title=title;this.quantity=quantity;this.paymentMode=paymentMode;
    }

    public String getTitle() {
        return title;
    }

    public int getQuantity() {
        return quantity;
    }

    public String getPaymentMode() {
        return paymentMode;
    }

    public double getOrderPrice() {
        return orderPrice;
    }

    public void setOrderPrice(double orderPrice) {
        this.orderPrice = orderPrice;
    }

    public String getTrackingId() {
        return trackingId;
    }

    public void setTrackingId(String trackingId) {
        this.trackingId = trackingId;
    }

    public String generateTrackingId() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: generateTrackingId");
    }
}
