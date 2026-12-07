package com.salesmanager.core.model.coupon;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import javax.persistence.*;

@Entity
@Table(name = "COUPON_POLICY")
public class CouponPolicy {
    @Id @Column(name = "ID", length = 36)
    private String id = UUID.randomUUID().toString();
    @Column(name = "STORE_ID", nullable = false)
    private Integer storeId;
    @Column(name = "ACTIVE_STORE_ID")
    private Integer activeStoreId;
    @Column(name = "NAME", nullable = false, length = 100)
    private String name;
    @Column(name = "DISCOUNT_AMOUNT", nullable = false, precision = 19, scale = 4)
    private BigDecimal discountAmount;
    @Column(name = "MINIMUM_AMOUNT", nullable = false, precision = 19, scale = 4)
    private BigDecimal minimumAmount;
    @Column(name = "VALID_DAYS", nullable = false)
    private Integer validDays;
    @Column(name = "STARTS_AT", nullable = false)
    private Instant startsAt;
    @Column(name = "ENDS_AT", nullable = false)
    private Instant endsAt;
    @Column(name = "ACTIVE", nullable = false)
    private boolean active = false;
    @Column(name = "CURRENCY", nullable = false)
    private String currency;
    @Version @Column(name = "VERSION")
    private long version = 0;

    public String getId() { return id; }
    public Integer getStoreId() { return storeId; }
    public void setStoreId(Integer storeId) { this.storeId = storeId; if (active) this.activeStoreId = storeId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }
    public BigDecimal getMinimumAmount() { return minimumAmount; }
    public void setMinimumAmount(BigDecimal minimumAmount) { this.minimumAmount = minimumAmount; }
    public Integer getValidDays() { return validDays; }
    public void setValidDays(Integer validDays) { this.validDays = validDays; }
    public Instant getStartsAt() { return startsAt; }
    public void setStartsAt(Instant startsAt) { this.startsAt = startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public void setEndsAt(Instant endsAt) { this.endsAt = endsAt; }
    public boolean getActive() { return active; }
    public void setActive(boolean active) { this.active = active; this.activeStoreId = active ? storeId : null; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
}
