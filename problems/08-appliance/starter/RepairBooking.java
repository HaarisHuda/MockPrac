/** RepairBooking — complete the TODO methods. */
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
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: checkPartAvailability");
    }

    public String generateServiceId() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: generateServiceId");
    }

    @Override
    public double calculateServiceAmount() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: calculateServiceAmount");
    }
}
