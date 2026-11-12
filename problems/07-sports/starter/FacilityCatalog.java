/** FacilityCatalog — complete the TODO methods. */
public class FacilityCatalog {
    public static String[] names = {"Badminton", "Tennis", "Swimming"};
    public static int[] hourlyRates = {200, 400, 150};
    public static int[] availableHours = {6, 4, 8};

    public FacilityCatalog() {
        
    }

    public static int findIndex(String facilityName) {
        for(int i=0;i<names.length;i++)if(names[i].equalsIgnoreCase(facilityName))return i;return -1;
    }
}
