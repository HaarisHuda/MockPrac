/** WorkspaceRental — complete the TODO methods. */
public class WorkspaceRental {
    private int area;
    private float deposit;

    public WorkspaceRental(int area) {
        this.area = area;
    }

    public int getArea() {
        return area;
    }

    public float getDeposit() {
        return deposit;
    }

    public void setDeposit(float deposit) {
        this.deposit = deposit;
    }

    public void calculateDeposit() {
        deposit = area >= 100 && area <= 10000 ? area * 10.0f : -1.0f;
    }
}
