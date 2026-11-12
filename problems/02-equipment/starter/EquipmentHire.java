/** EquipmentHire — complete the TODO methods. */
public class EquipmentHire extends Rental {
    private String equipmentName;

    public EquipmentHire(Member member, int days, String equipmentName) {
        super(member,days);this.equipmentName=equipmentName;
    }

    @Override
    public double calculateFinalAmount() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: calculateFinalAmount");
    }
}
