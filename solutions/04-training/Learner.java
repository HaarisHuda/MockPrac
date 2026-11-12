/** Learner — reference implementation. */
public class Learner {
    private String name;
    private int age;
    private int score;

    public Learner(String name, int age, int score) {
        this.name=name;this.age=age;this.score=score;
    }

    public String getName() {
        return name;
    }

    public int getAge() {
        return age;
    }

    public int getScore() {
        return score;
    }

    public boolean validateLearner() {
        return age>=18&&age<=60&&score>=0&&score<=100;
    }

    public float calculateScholarship(float fee) {
        if(!validateLearner())return -1.0f;return score>=90?fee*0.20f:score>=75?fee*0.10f:0.0f;
    }
}
