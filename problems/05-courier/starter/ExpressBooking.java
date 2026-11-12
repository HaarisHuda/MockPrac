/** ExpressBooking — complete the TODO methods. */
public class ExpressBooking extends ParcelBooking {
    private int deliveryHours;

    public ExpressBooking(Sender sender, int weight, char zone, int deliveryHours) {
        super(sender,weight,zone);this.deliveryHours=deliveryHours;
    }

    public int identifyExpressCharge() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: identifyExpressCharge");
    }

    @Override
    public void calculateCharge() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: calculateCharge");
    }
}
