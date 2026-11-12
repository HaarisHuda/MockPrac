/** OfficeForRent — complete the TODO methods. */
public class OfficeForRent extends WorkspaceRental {
    private int seats;
    private String[] facilities;
    private static String[][] facilityDetails = {{"Security", "Parking", "PowerBackup"}, {"2000", "3400", "2900"}};

    public OfficeForRent(int area, int seats, String[] facilities) {
        super(area); this.seats = seats; this.facilities = facilities;
    }

    public int getSeats() {
        return seats;
    }

    public String[] getFacilities() {
        return facilities;
    }

    public boolean validateSeats() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: validateSeats");
    }

    @Override
    public void calculateDeposit() {
        // TODO: implement the rules in the problem statement.
        throw new UnsupportedOperationException("TODO: calculateDeposit");
    }
}
