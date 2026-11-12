/** ParcelBooking — complete the TODO methods. */
public class ParcelBooking {
    private Sender sender;
    private int weight;
    private char zone;
    private float charge;

    public ParcelBooking(Sender sender, int weight, char zone) {
        this.sender=sender;this.weight=weight;this.zone=zone;
    }

    public Sender getSender() {
        return sender;
    }

    public int getWeight() {
        return weight;
    }

    public char getZone() {
        return zone;
    }

    public float getCharge() {
        return charge;
    }

    public void setCharge(float charge) {
        this.charge = charge;
    }

    public void calculateCharge() {
        int rate=Character.toUpperCase(zone)=='L'?40:Character.toUpperCase(zone)=='N'?70:-1;
        charge=sender==null||weight<1||weight>20||rate==-1?-1.0f:weight*rate;
    }
}
