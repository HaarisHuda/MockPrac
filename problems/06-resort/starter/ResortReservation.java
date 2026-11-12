/** ResortReservation — complete the TODO methods. */
public class ResortReservation extends Reservation {
    private String roomType;
    private String[] services;
    private static String[][] serviceDetails = {{"Breakfast", "Airport", "Spa"}, {"300", "800", "1200"}};

    public ResortReservation(Guest guest, int nights, String roomType, String[] services) {
        super(guest,nights);this.roomType=roomType;this.services=services;
    }

    public float calculateServiceCharge() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: calculateServiceCharge");
    }

    @Override
    public double calculateBill() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: calculateBill");
    }
}
