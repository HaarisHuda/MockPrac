/** Reservation — complete the TODO methods. */
public class Reservation {
    private Guest guest;
    private int nights;

    public Reservation(Guest guest, int nights) {
        this.guest=guest;this.nights=nights;
    }

    public Guest getGuest() {
        return guest;
    }

    public int getNights() {
        return nights;
    }

    public boolean validateNights() {
        return nights>=1&&nights<=14;
    }

    public double calculateBill() {
        return -1.0;
    }
}
