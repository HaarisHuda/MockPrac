/** RoomRates — reference implementation. */
public class RoomRates {
    private static String[] types = {"Standard", "Deluxe", "Suite"};
    private static int[] rates = {2000, 3500, 5000};

    public RoomRates() {
        
    }

    public static int findRate(String roomType) {
        for(int i=0;i<types.length;i++)if(types[i].equalsIgnoreCase(roomType))return rates[i];return -1;
    }
}
