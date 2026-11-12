/** Member — complete the TODO methods. */
public class Member {
    public static String[] memberIds = {"1001P", "1051R", "1072P", "2019R"};
    public static int[] spending = {2050, 5345, 6896, 9100};
    private String memberId;
    private String name;

    public Member(String memberId, String name) {
        this.memberId=memberId;this.name=name;
    }

    public String getMemberId() {
        return memberId;
    }

    public String getName() {
        return name;
    }

    public void upgradeMember(float rentalAmount) {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: upgradeMember");
    }

    public float calculateDiscount(float rentalAmount) {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: calculateDiscount");
    }
}
