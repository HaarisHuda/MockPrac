/** OnlineBookstore — reference implementation. */
public class OnlineBookstore extends BookCatalog {
    private BookOrder order;
    private int discountPercentage;

    public OnlineBookstore(BookOrder order) {
        this.order=order;
    }

    public BookOrder getOrder() {
        return order;
    }

    public void identifyDiscount() {
        discountPercentage="Prepaid".equals(order.getPaymentMode())?5:"COD".equals(order.getPaymentMode())?0:-1;
    }

    public int checkStock() {
        for(int i=0;i<titles.length;i++)if(titles[i].equals(order.getTitle())) {
         if(order.getQuantity()<=0 || order.getQuantity()>stock[i])return -1;
         stock[i]-=order.getQuantity();return order.getQuantity();
        }return -1;
    }

    @Override
    public float findPrice(String title) {
        float price=super.findPrice(title);if(price==-1.0f)return -1.0f;
        identifyDiscount();return discountPercentage==-1?-1.0f:price-price*discountPercentage/100.0f;
    }

    public void dispatchOrder() {
        int quantity=checkStock();float price=findPrice(order.getTitle());
        if(quantity==-1||price==-1.0f){order.setOrderPrice(-1.0);order.setTrackingId("NA");return;}
        order.setOrderPrice(quantity*(double)price);order.generateTrackingId();
    }
}
