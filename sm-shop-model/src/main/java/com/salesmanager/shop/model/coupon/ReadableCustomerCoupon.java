package com.salesmanager.shop.model.coupon;

import java.math.BigDecimal;
import java.time.Instant;
import com.salesmanager.core.model.coupon.CustomerCoupon;

public class ReadableCustomerCoupon {
    private final CustomerCoupon coupon;
    public ReadableCustomerCoupon(CustomerCoupon coupon) { this.coupon = coupon; }
    public String getId() { return coupon.getId(); }
    public String getCode() { return coupon.getId(); }
    public String getName() { return coupon.getName(); }
    public BigDecimal getDiscountAmount() { return coupon.getDiscountAmount(); }
    public BigDecimal getMinimumAmount() { return coupon.getMinimumAmount(); }
    public BigDecimal getMinimumOrderAmount() { return coupon.getMinimumAmount(); }
    public String getCurrency() { return coupon.getCurrency(); }
    public Instant getIssuedAt() { return coupon.getIssuedAt(); }
    public Instant getExpiresAt() { return coupon.getExpiresAt(); }
    public String getStatus() { return coupon.getEffectiveStatus(); }
    public boolean isUsed() { return "USED".equals(coupon.getEffectiveStatus()); }
}
