/** FacilityBooking — complete the TODO methods. */
public class FacilityBooking {
    private Player player;
    private String facilityName;
    private int hours;
    private float amount;
    private String bookingId = "NA";
    private static int counter = 700;

    public FacilityBooking(Player player, String facilityName, int hours) {
        this.player=player;this.facilityName=facilityName;this.hours=hours;
    }

    public Player getPlayer() {
        return player;
    }

    public float getAmount() {
        return amount;
    }

    public String getBookingId() {
        return bookingId;
    }

    public boolean validateHours() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: validateHours");
    }

    public int checkAvailability() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: checkAvailability");
    }

    public String generateBookingId() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: generateBookingId");
    }

    public void bookFacility() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: bookFacility");
    }
}
