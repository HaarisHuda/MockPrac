/** EquipmentRates — reference implementation. */
public class EquipmentRates {
    private static String[] equipmentNames = {"Camera", "Projector", "Speaker"};
    private static int[] dailyRates = {800, 1200, 500};

    public EquipmentRates() {
        
    }

    public static int identifyDailyRate(String equipmentName) {
        for(int i=0;i<equipmentNames.length;i++)if(equipmentNames[i].equalsIgnoreCase(equipmentName))return dailyRates[i];return -1;
    }
}
