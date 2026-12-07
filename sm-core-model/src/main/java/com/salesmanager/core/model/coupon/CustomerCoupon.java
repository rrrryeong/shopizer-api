package com.salesmanager.core.model.coupon;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import javax.persistence.*;

@Entity
@Table(name = "CUSTOMER_COUPON", uniqueConstraints = @UniqueConstraint(name = "UK_COUPON_SIGNUP_POLICY", columnNames = {"STORE_ID", "CUSTOMER_ID", "POLICY_ID", "ISSUE_REASON"}))
public class CustomerCoupon {
    @Id @Column(name = "ID", length = 36)
    private String id = UUID.randomUUID().toString();
    @Column(name = "STORE_ID", nullable = false)
    private Integer storeId;
    @Column(name = "CUSTOMER_ID", nullable = false)
    private Long customerId;
    @Column(name = "POLICY_ID", nullable = false)
    private String policyId;
    @Column(name = "ISSUE_REASON", nullable = false)
    private String reason = "SIGNUP";
    @Column(name = "NAME", nullable = false, length = 100)
    private String name;
    @Column(name = "DISCOUNT_AMOUNT", nullable = false, precision = 19, scale = 4)
    private BigDecimal discountAmount;
    @Column(name = "MINIMUM_AMOUNT", nullable = false, precision = 19, scale = 4)
    private BigDecimal minimumAmount;
    @Column(name = "CURRENCY", nullable = false)
    private String currency;
    @Column(name = "ISSUED_AT", nullable = false)
    private Instant issuedAt;
    @Column(name = "EXPIRES_AT", nullable = false)
    private Instant expiresAt;
    @Column(name = "STATUS", nullable = false)
    private String status = "AVAILABLE";
    @Column(name = "ATTEMPT_ID", length = 36)
    private String attemptId;
    @Version @Column(name = "VERSION")
    private long version = 0;

    @Transient
    public String getEffectiveStatus() {
        return "AVAILABLE".equals(status) && !Instant.now().isBefore(expiresAt) ? "EXPIRED" : status;
    }
    public String getId() { return id; }
    public Integer getStoreId() { return storeId; }
    public void setStoreId(Integer storeId) { this.storeId = storeId; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public String getPolicyId() { return policyId; }
    public void setPolicyId(String policyId) { this.policyId = policyId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }
    public BigDecimal getMinimumAmount() { return minimumAmount; }
    public void setMinimumAmount(BigDecimal minimumAmount) { this.minimumAmount = minimumAmount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public Instant getIssuedAt() { return issuedAt; }
    public void setIssuedAt(Instant issuedAt) { this.issuedAt = issuedAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getAttemptId() { return attemptId; }
    public void setAttemptId(String attemptId) { this.attemptId = attemptId; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
}
