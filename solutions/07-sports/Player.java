/** Player — reference implementation. */
public class Player {
    private String playerId;
    private char membership;

    public Player(String playerId, char membership) {
        this.playerId=playerId;this.membership=membership;
    }

    public String getPlayerId() {
        return playerId;
    }

    public float calculateConcession(float amount) {
        switch(Character.toUpperCase(membership)){case 'P':return amount*0.20f;case 'R':return amount*0.10f;case 'N':return 0.0f;default:return -1.0f;}
    }
}
