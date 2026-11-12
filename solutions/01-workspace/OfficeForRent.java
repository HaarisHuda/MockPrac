/** OfficeForRent — reference implementation. */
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
        return seats > 0 && seats < 51;
    }

    @Override
    public void calculateDeposit() {
        super.calculateDeposit();
        float basic = getDeposit();
        if (basic == -1.0f || !validateSeats() || facilities == null) { setDeposit(-1.0f); return; }
        float charge = 0.0f;
        for (String facility : facilities) for (int i = 0; i < facilityDetails[0].length; i++)
            if (facilityDetails[0][i].equalsIgnoreCase(facility)) charge += Float.parseFloat(facilityDetails[1][i]);
        setDeposit(charge == 0.0f ? -1.0f : basic + seats * 1200.0f + charge);
    }
}
