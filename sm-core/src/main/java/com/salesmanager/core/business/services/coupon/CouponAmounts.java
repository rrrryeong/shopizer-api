package com.salesmanager.core.business.services.coupon;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import com.salesmanager.core.model.coupon.CouponException;

/** Allocation rounds down, then distributes minor units in stable cart-line order. */
public final class CouponAmounts {
    private CouponAmounts() { }

    public static List<BigDecimal> allocate(List<BigDecimal> lines, BigDecimal discount, int scale) {
        BigDecimal total = lines.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (lines.stream().anyMatch(v -> v.signum() < 0) || discount.signum() < 0
                || discount.compareTo(total) > 0) throw new CouponException("INVALID_COUPON_AMOUNT");
        BigDecimal remaining = discount.setScale(scale, RoundingMode.UNNECESSARY);
        List<BigDecimal> result = new ArrayList<>();
        for (BigDecimal line : lines) {
            BigDecimal part = total.signum() == 0 ? BigDecimal.ZERO.setScale(scale)
                    : discount.multiply(line).divide(total, scale, RoundingMode.DOWN);
            result.add(part);
            remaining = remaining.subtract(part);
        }
        BigDecimal unit = BigDecimal.ONE.movePointLeft(scale);
        for (int i = 0; remaining.signum() > 0 && i < lines.size(); i++) {
            if (lines.get(i).subtract(result.get(i)).compareTo(unit) >= 0) {
                result.set(i, result.get(i).add(unit));
                remaining = remaining.subtract(unit);
            }
        }
        if (remaining.signum() != 0) throw new CouponException("INVALID_CURRENCY_PRECISION");
        return result;
    }
}
