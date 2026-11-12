/** EquipmentHire — reference implementation. */
public class EquipmentHire extends Rental {
    private String equipmentName;

    public EquipmentHire(Member member, int days, String equipmentName) {
        super(member,days);this.equipmentName=equipmentName;
    }

    @Override
    public double calculateFinalAmount() {
        int rate=EquipmentRates.identifyDailyRate(equipmentName);
        if(rate==-1 || !validateDays() || getMember()==null)return -1.0;
        float rentalAmount=getDays()*rate;float discount=getMember().calculateDiscount(rentalAmount);
        if(discount==-1.0f)return -1.0;
        double amount=(double)(rentalAmount-discount);
        for(int i=0;i<Member.memberIds.length;i++)if(Member.memberIds[i].equals(getMember().getMemberId())) {Member.spending[i]+=(int)amount;break;}
        return amount;
    }
}
