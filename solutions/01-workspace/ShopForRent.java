/** ShopForRent — reference implementation. */
public class ShopForRent extends WorkspaceRental {
    private char shopType;

    public ShopForRent(int area, char shopType) {
        super(area); this.shopType = shopType;
    }

    public int identifyShopCharge() {
        switch (Character.toUpperCase(shopType)) { case 'A': return 45000; case 'B': return 30000; case 'C': return 25000; default: return -1; }
    }

    @Override
    public void calculateDeposit() {
        super.calculateDeposit();
        float basic = getDeposit(); int charge = identifyShopCharge();
        setDeposit(basic == -1.0f || charge == -1 ? -1.0f : basic + charge);
    }
}
