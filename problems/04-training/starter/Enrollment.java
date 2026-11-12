/** Enrollment — complete the TODO methods. */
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
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: checkEligibility");
    }

    public String generateEnrollmentId() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: generateEnrollmentId");
    }

    public void enroll() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: enroll");
    }
}
