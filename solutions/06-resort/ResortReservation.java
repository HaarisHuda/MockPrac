/** ResortReservation — reference implementation. */
public class ResortReservation extends Reservation {
    private String roomType;
    private String[] services;
    private static String[][] serviceDetails = {{"Breakfast", "Airport", "Spa"}, {"300", "800", "1200"}};

    public ResortReservation(Guest guest, int nights, String roomType, String[] services) {
        super(guest,nights);this.roomType=roomType;this.services=services;
    }

    public float calculateServiceCharge() {
        if(services==null)return -1.0f;float total=0.0f;
        for(String service:services){boolean found=false;for(int i=0;i<serviceDetails[0].length;i++)if(serviceDetails[0][i].equalsIgnoreCase(service)){total+=Float.parseFloat(serviceDetails[1][i]);found=true;break;}if(!found)return -1.0f;}return total;
    }

    @Override
    public double calculateBill() {
        int rate=RoomRates.findRate(roomType);float service=calculateServiceCharge();
        if(rate==-1||!validateNights()||getGuest()==null||service==-1.0f)return -1.0;
        float roomAmount=getNights()*rate;float discount=getGuest().calculateDiscount(roomAmount);
        return discount==-1.0f?-1.0:(double)(roomAmount-discount+service);
    }
}
