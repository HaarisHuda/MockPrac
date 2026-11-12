/** StandardBooking — complete the TODO methods. */
public class StandardBooking extends ParcelBooking {
    private String packaging;

    public StandardBooking(Sender sender, int weight, char zone, String packaging) {
        super(sender,weight,zone);this.packaging=packaging;
    }

    public int identifyPackagingCharge() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: identifyPackagingCharge");
    }

    @Override
    public void calculateCharge() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: calculateCharge");
    }
}
