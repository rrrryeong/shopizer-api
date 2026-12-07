package com.salesmanager.core.model.order;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import com.salesmanager.core.model.shipping.ShippingSummary;
import com.salesmanager.core.model.shoppingcart.ShoppingCartItem;


/**
 * This object is used as input object for many services
 * such as order total calculation and tax calculation
 * @author Carl Samson
 *
 */
public class OrderSummary implements Serializable {
	
	
	/**
	 * 
	 */
	private static final long serialVersionUID = 1L;
	private OrderSummaryType orderSummaryType = OrderSummaryType.ORDERTOTAL;
	private ShippingSummary shippingSummary;
    private java.math.BigDecimal couponSubtotal;
    public java.math.BigDecimal getCouponSubtotal() { return couponSubtotal; }
    public void setCouponSubtotal(java.math.BigDecimal value) { couponSubtotal = value; }
    private String customerCouponId;
    private String couponAttemptKey;
    private String couponCartCode;
    private Long couponCustomerId;
    private java.util.Map<ShoppingCartItem, java.math.BigDecimal> couponAllocations = new java.util.IdentityHashMap<>();
    public String getCustomerCouponId() { return customerCouponId; }
    public void setCustomerCouponId(String id) { customerCouponId = id; }
    public String getCouponAttemptKey() { return couponAttemptKey; }
    public void setCouponAttemptKey(String key) { couponAttemptKey = key; }
    public String getCouponCartCode() { return couponCartCode; }
    public void setCouponCartCode(String code) { couponCartCode = code; }
    public Long getCouponCustomerId() { return couponCustomerId; }
    public void setCouponCustomerId(Long id) { couponCustomerId = id; }
    public java.util.Map<ShoppingCartItem, java.math.BigDecimal> getCouponAllocations() { return couponAllocations; }

	private String promoCode;
	private List<ShoppingCartItem> products = new ArrayList<ShoppingCartItem>();

	public void setProducts(List<ShoppingCartItem> products) {
		this.products = products;
	}
	public List<ShoppingCartItem> getProducts() {
		return products;
	}
	public void setShippingSummary(ShippingSummary shippingSummary) {
		this.shippingSummary = shippingSummary;
	}
	public ShippingSummary getShippingSummary() {
		return shippingSummary;
	}
	public OrderSummaryType getOrderSummaryType() {
		return orderSummaryType;
	}
	public void setOrderSummaryType(OrderSummaryType orderSummaryType) {
		this.orderSummaryType = orderSummaryType;
	}
	public String getPromoCode() {
		return promoCode;
	}
	public void setPromoCode(String promoCode) {
		this.promoCode = promoCode;
	}

}
