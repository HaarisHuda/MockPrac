/** BookCatalog — complete the TODO methods. */
public class BookCatalog {
    public static String[] titles = {"Java", "Networks", "Databases"};
    public static float[] prices = {400.0f, 500.0f, 600.0f};
    public static int[] stock = {10, 20, 15};

    public BookCatalog() {
        
    }

    public float findPrice(String title) {
        for(int i=0;i<titles.length;i++)if(titles[i].equals(title))return prices[i];return -1.0f;
    }
}
