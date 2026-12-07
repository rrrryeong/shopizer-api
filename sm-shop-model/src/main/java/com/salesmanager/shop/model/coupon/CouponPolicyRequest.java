package com.salesmanager.shop.model.coupon;

import java.math.BigDecimal;
import java.time.Instant;
import javax.validation.constraints.*;
import com.salesmanager.core.model.coupon.CouponPolicy;

public class CouponPolicyRequest {
    @NotBlank @Size(max = 100) private String name;
    @NotNull @DecimalMin("0.0001") private BigDecimal discountAmount;
    @NotNull @DecimalMin("0") private BigDecimal minimumAmount;
    @NotNull @Min(1) @Max(3650) private Integer validDays;
    @NotNull private Instant startsAt;
    @NotNull private Instant endsAt;
    public String getName() { return name; }
    public void setName(String v) { name = v; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal v) { discountAmount = v; }
    public BigDecimal getMinimumAmount() { return minimumAmount; }
    public void setMinimumAmount(BigDecimal v) { minimumAmount = v; }
    public Integer getValidDays() { return validDays; }
    public void setValidDays(Integer v) { validDays = v; }
    public Instant getStartsAt() { return startsAt; }
    public void setStartsAt(Instant v) { startsAt = v; }
    public Instant getEndsAt() { return endsAt; }
    public void setEndsAt(Instant v) { endsAt = v; }
    public CouponPolicy toPolicy() {
        CouponPolicy p = new CouponPolicy(); p.setName(name); p.setDiscountAmount(discountAmount);
        p.setMinimumAmount(minimumAmount); p.setValidDays(validDays); p.setStartsAt(startsAt); p.setEndsAt(endsAt);
        return p;
    }
}
