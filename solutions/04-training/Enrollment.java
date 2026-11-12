/** Enrollment — reference implementation. */
public class Enrollment {
    private Learner learner;
    private String courseCode;
    private float payableFee;
    private String enrollmentId = "NA";
    private static int counter = 501;

    public Enrollment(Learner learner, String courseCode) {
        this.learner=learner;this.courseCode=courseCode;
    }

    public Learner getLearner() {
        return learner;
    }

    public float getPayableFee() {
        return payableFee;
    }

    public String getEnrollmentId() {
        return enrollmentId;
    }

    public int checkEligibility() {
        int i=CourseCatalog.findCourseIndex(courseCode);if(i==-1||learner==null||!learner.validateLearner()||learner.getScore()<CourseCatalog.minimumScores[i])return -1;return i;
    }

    public String generateEnrollmentId() {
        enrollmentId="EN"+counter++;return enrollmentId;
    }

    public void enroll() {
        int i=checkEligibility();if(i==-1||CourseCatalog.seats[i]<=0){payableFee=-1.0f;enrollmentId="NA";return;}
        payableFee=CourseCatalog.fees[i]-learner.calculateScholarship(CourseCatalog.fees[i]);CourseCatalog.seats[i]--;generateEnrollmentId();
    }
}
