/** Appliance — reference implementation. */
public class Appliance {
    private String serialNumber;
    private int ageMonths;

    public Appliance(String serialNumber, int ageMonths) {
        this.serialNumber=serialNumber;this.ageMonths=ageMonths;
    }

    public String getSerialNumber() {
        return serialNumber;
    }

    public boolean isUnderWarranty() {
        return ageMonths>=0&&ageMonths<=12;
    }
}
