/** StandardBooking — reference implementation. */
public class StandardBooking extends ParcelBooking {
    private String packaging;

    public StandardBooking(Sender sender, int weight, char zone, String packaging) {
        super(sender,weight,zone);this.packaging=packaging;
    }

    public int identifyPackagingCharge() {
        return "Box".equalsIgnoreCase(packaging)?60:"Envelope".equalsIgnoreCase(packaging)?20:-1;
    }

    @Override
    public void calculateCharge() {
        super.calculateCharge();float basic=getCharge();int packing=identifyPackagingCharge();
        if(basic==-1.0f||packing==-1){setCharge(-1.0f);return;}
        float gross=basic+packing;setCharge(gross-getSender().calculateConcession(gross));
    }
}
