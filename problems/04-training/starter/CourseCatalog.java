/** CourseCatalog — complete the TODO methods. */
public class CourseCatalog {
    public static String[] codes = {"J101", "W201", "D301"};
    public static float[] fees = {4000.0f, 6000.0f, 8000.0f};
    public static int[] minimumScores = {50, 60, 70};
    public static int[] seats = {2, 3, 1};

    public CourseCatalog() {
        
    }

    public static int findCourseIndex(String code) {
        for(int i=0;i<codes.length;i++)if(codes[i].equalsIgnoreCase(code))return i;return -1;
    }
}
