package com.salesmanager.core.model.coupon;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import javax.persistence.*;

@Entity
@Table(name = "COUPON_ATTEMPT", indexes = {@Index(name = "IX_COUPON_ATTEMPT_ORDER", columnList = "ORDER_ID"), @Index(name = "IX_COUPON_ATTEMPT_PENDING", columnList = "STORE_ID,STATUS")}, uniqueConstraints = @UniqueConstraint(name = "UK_COUPON_REQUEST", columnNames = {"STORE_ID", "REQUEST_KEY"}))
public class CouponAttempt {
    @Id @Column(name = "ID", length = 36)
    private String id = UUID.randomUUID().toString();
    @Column(name = "STORE_ID", nullable = false)
    private Integer storeId;
    @Column(name = "CUSTOMER_ID", nullable = false)
    private Long customerId;
    @Column(name = "COUPON_ID", nullable = false)
    private String couponId;
    @Column(name = "CART_CODE", nullable = false)
    private String cartCode;
    @Column(name = "REQUEST_KEY", nullable = false)
    private String requestKey;
    @Column(name = "STATUS", nullable = false)
    private String status = "RESERVED";
    @Column(name = "CREATED_AT", nullable = false)
    private Instant createdAt;
    @Column(name = "ORDER_ID")
    private Long orderId;
    @Column(name = "NOTE", length = 255)
    private String note;

    public String getId() { return id; }
    public Integer getStoreId() { return storeId; }
    public void setStoreId(Integer storeId) { this.storeId = storeId; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public String getCouponId() { return couponId; }
    public void setCouponId(String couponId) { this.couponId = couponId; }
    public String getCartCode() { return cartCode; }
    public void setCartCode(String cartCode) { this.cartCode = cartCode; }
    public String getRequestKey() { return requestKey; }
    public void setRequestKey(String requestKey) { this.requestKey = requestKey; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
