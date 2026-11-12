/** PartsCatalog — reference implementation. */
public class PartsCatalog {
    public static String[] names = {"Filter", "Motor", "Sensor"};
    public static float[] prices = {500.0f, 2000.0f, 800.0f};
    public static int[] stock = {5, 2, 4};

    public PartsCatalog() {
        
    }

    public static int findPartIndex(String partName) {
        for(int i=0;i<names.length;i++)if(names[i].equalsIgnoreCase(partName))return i;return -1;
    }
}
