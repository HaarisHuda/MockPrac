/** ServiceBooking — complete the TODO methods. */
public class ServiceBooking {
    private Appliance appliance;
    private char serviceType;

    public ServiceBooking(Appliance appliance, char serviceType) {
        this.appliance=appliance;this.serviceType=serviceType;
    }

    public Appliance getAppliance() {
        return appliance;
    }

    public int identifyLabourCharge() {
        return Character.toUpperCase(serviceType)=='R'?400:Character.toUpperCase(serviceType)=='E'?700:-1;
    }

    public double calculateServiceAmount() {
        return -1.0;
    }
}
