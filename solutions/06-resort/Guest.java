/** Guest — reference implementation. */
public class Guest {
    private String guestId;
    private char tier;

    public Guest(String guestId, char tier) {
        this.guestId=guestId;this.tier=tier;
    }

    public String getGuestId() {
        return guestId;
    }

    public float calculateDiscount(float roomAmount) {
        switch(Character.toUpperCase(tier)){case 'G':return roomAmount*0.15f;case 'S':return roomAmount*0.10f;case 'N':return 0.0f;default:return -1.0f;}
    }
}
