/** RepairBooking — reference implementation. */
public class RepairBooking extends ServiceBooking {
    private String partName;
    private int quantity;
    private String serviceId = "NA";
    private static int counter = 900;

    public RepairBooking(Appliance appliance, char serviceType, String partName, int quantity) {
        super(appliance,serviceType);this.partName=partName;this.quantity=quantity;
    }

    public String getServiceId() {
        return serviceId;
    }

    public int checkPartAvailability() {
        int i=PartsCatalog.findPartIndex(partName);return i==-1||quantity<1||quantity>3||PartsCatalog.stock[i]<quantity?-1:i;
    }

    public String generateServiceId() {
        serviceId="SV"+counter++;return serviceId;
    }

    @Override
    public double calculateServiceAmount() {
        int i=checkPartAvailability(),labour=identifyLabourCharge();
        if(i==-1||labour==-1||getAppliance()==null){serviceId="NA";return -1.0;}
        float partAmount=quantity*PartsCatalog.prices[i];
        double amount=getAppliance().isUnderWarranty()?partAmount*0.5f:partAmount+labour;
        PartsCatalog.stock[i]-=quantity;generateServiceId();return amount;
    }
}
