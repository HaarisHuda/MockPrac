/** ExpressBooking — reference implementation. */
public class ExpressBooking extends ParcelBooking {
    private int deliveryHours;

    public ExpressBooking(Sender sender, int weight, char zone, int deliveryHours) {
        super(sender,weight,zone);this.deliveryHours=deliveryHours;
    }

    public int identifyExpressCharge() {
        return deliveryHours==12?300:deliveryHours==24?150:-1;
    }

    @Override
    public void calculateCharge() {
        super.calculateCharge();float basic=getCharge();int extra=identifyExpressCharge();
        if(basic==-1.0f||extra==-1){setCharge(-1.0f);return;}
        setCharge(basic-getSender().calculateConcession(basic)+extra);
    }
}
