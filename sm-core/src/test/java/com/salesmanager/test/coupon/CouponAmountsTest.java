package com.salesmanager.test.coupon;

import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import com.salesmanager.core.business.services.coupon.CouponAmounts;
import static org.junit.jupiter.api.Assertions.*;

class CouponAmountsTest {
    @Test void allocatesOneFixedDiscountAcrossQuantitiesWithoutLosingMinorUnits() {
        List<BigDecimal> result = CouponAmounts.allocate(Arrays.asList(new BigDecimal("20.00"), new BigDecimal("10.00")), new BigDecimal("5.00"), 2);
        assertEquals(Arrays.asList(new BigDecimal("3.34"), new BigDecimal("1.66")), result);
        assertEquals(new BigDecimal("5.00"), result.stream().reduce(BigDecimal.ZERO, BigDecimal::add));
    }
    @Test void handlesZeroDecimalCurrencyAndFullMerchandiseDiscount() {
        assertEquals(Arrays.asList(new BigDecimal("2"), new BigDecimal("1")), CouponAmounts.allocate(
                Arrays.asList(new BigDecimal("2"), new BigDecimal("1")), new BigDecimal("3"), 0));
    }
    @Test void allocationsNeverExceedLineAmountIncludingTinyLines() {
        Random random = new Random(1);
        for (int run = 0; run < 1000; run++) {
            List<BigDecimal> bases = Arrays.asList(BigDecimal.valueOf(random.nextInt(100), 2), BigDecimal.valueOf(random.nextInt(100), 2), BigDecimal.valueOf(random.nextInt(100), 2));
            BigDecimal total = bases.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal discount = total.divide(BigDecimal.valueOf(2), 2, java.math.RoundingMode.DOWN);
            List<BigDecimal> parts = CouponAmounts.allocate(bases, discount, 2);
            assertEquals(discount, parts.stream().reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add));
            for (int i = 0; i < bases.size(); i++) assertTrue(parts.get(i).signum() >= 0 && parts.get(i).compareTo(bases.get(i)) <= 0);
        }
    }
}
