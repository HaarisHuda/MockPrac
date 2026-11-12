/** FacilityBooking — reference implementation. */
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
        return hours>=1&&hours<=3;
    }

    public int checkAvailability() {
        int i=FacilityCatalog.findIndex(facilityName);return i==-1||!validateHours()||FacilityCatalog.availableHours[i]<hours?-1:i;
    }

    public String generateBookingId() {
        bookingId="SP"+counter++;return bookingId;
    }

    public void bookFacility() {
        int i=checkAvailability();if(i==-1||player==null){amount=-1.0f;bookingId="NA";return;}
        float gross=hours*FacilityCatalog.hourlyRates[i];float concession=player.calculateConcession(gross);
        if(concession==-1.0f){amount=-1.0f;bookingId="NA";return;}
        amount=gross-concession;FacilityCatalog.availableHours[i]-=hours;generateBookingId();
    }
}
