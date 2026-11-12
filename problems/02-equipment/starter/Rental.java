/** Rental — complete the TODO methods. */
public class Rental {
    private Member member;
    private int days;

    public Rental(Member member, int days) {
        this.member=member;this.days=days;
    }

    public Member getMember() {
        return member;
    }

    public int getDays() {
        return days;
    }

    public boolean validateDays() {
        return days>=1 && days<=30;
    }

    public double calculateFinalAmount() {
        return -1.0;
    }
}
