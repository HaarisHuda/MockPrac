/** Member — reference implementation. */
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
        for (int i=0;i<memberIds.length;i++) if(memberIds[i].equals(memberId)) {
         if(memberId.endsWith("R") && spending[i]+rentalAmount>=10000.0f) { memberId=memberId.substring(0,memberId.length()-1)+"P"; memberIds[i]=memberId; } return;
        }
    }

    public float calculateDiscount(float rentalAmount) {
        boolean found=false;for(String id:memberIds)if(id.equals(memberId))found=true;
        if(!found)return -1.0f;
        upgradeMember(rentalAmount);return rentalAmount*(memberId.endsWith("P")?0.15f:0.10f);
    }
}
