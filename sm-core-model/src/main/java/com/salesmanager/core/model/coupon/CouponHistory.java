package com.salesmanager.core.model.coupon;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import javax.persistence.*;

@Entity
@Table(name = "COUPON_HISTORY", indexes = @Index(name = "IX_COUPON_HISTORY_STORE", columnList = "STORE_ID,CREATED_AT"))
public class CouponHistory {
    @Id @Column(name = "ID", length = 36)
    private String id = UUID.randomUUID().toString();
    @Column(name = "STORE_ID", nullable = false)
    private Integer storeId;
    @Column(name = "COUPON_ID", nullable = false)
    private String couponId;
    @Column(name = "ACTION", nullable = false)
    private String action;
    @Column(name = "CREATED_AT", nullable = false)
    private Instant createdAt;
    @Column(name = "ATTEMPT_ID", length = 36)
    private String attemptId;
    @Column(name = "ORDER_ID")
    private Long orderId;

    public String getId() { return id; }
    public Integer getStoreId() { return storeId; }
    public void setStoreId(Integer storeId) { this.storeId = storeId; }
    public String getCouponId() { return couponId; }
    public void setCouponId(String couponId) { this.couponId = couponId; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public String getAttemptId() { return attemptId; }
    public void setAttemptId(String attemptId) { this.attemptId = attemptId; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
}
