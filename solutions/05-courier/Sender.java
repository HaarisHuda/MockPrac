/** Sender — reference implementation. */
public class Sender {
    private String senderId;
    private boolean member;

    public Sender(String senderId, boolean member) {
        this.senderId=senderId;this.member=member;
    }

    public String getSenderId() {
        return senderId;
    }

    public float calculateConcession(float amount) {
        return member ? amount*0.10f : 0.0f;
    }
}
