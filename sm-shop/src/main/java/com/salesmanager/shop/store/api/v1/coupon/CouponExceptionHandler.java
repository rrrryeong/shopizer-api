package com.salesmanager.shop.store.api.v1.coupon;

import java.util.Collections;
import java.util.Map;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import com.salesmanager.core.model.coupon.CouponException;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CouponExceptionHandler {
    @ExceptionHandler(CouponException.class)
    public ResponseEntity<Map<String, String>> handle(CouponException failure) {
        String code = failure.getCode();
        HttpStatus status = code.endsWith("NOT_FOUND") ? HttpStatus.NOT_FOUND
                : code.equals("CART_NOT_OWNED") ? HttpStatus.FORBIDDEN
                : code.startsWith("INVALID_") || code.equals("PAYMENT_ATTEMPT_ID_REQUIRED") ? HttpStatus.BAD_REQUEST
                : HttpStatus.CONFLICT;
        return ResponseEntity.status(status).body(Collections.singletonMap("code", code));
    }
}
