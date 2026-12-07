package com.salesmanager.core.model.coupon;

public class CouponException extends RuntimeException {
    private final String code;
    public CouponException(String code) { super(code); this.code = code; }
    public String getCode() { return code; }
}
