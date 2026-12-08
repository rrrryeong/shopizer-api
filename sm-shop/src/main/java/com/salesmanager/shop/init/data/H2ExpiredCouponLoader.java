package com.salesmanager.shop.init.data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.DependsOn;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.services.coupon.CouponService;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.payments.LocalCheckoutSupport;
import com.salesmanager.core.model.coupon.CouponPolicy;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;

/** Seeds an already-expired coupon for members of the local demo store. */
@Component
@Order(30)
@DependsOn("initializationLoader")
@ConditionalOnProperty(name = {"db.init.data", "db.init.expired-test-coupon"},
        havingValue = "true", matchIfMissing = true)
public class H2ExpiredCouponLoader implements ApplicationRunner {
    private static final String NAME = "2026년 11월 만료 테스트 쿠폰";
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDate NOVEMBER = LocalDate.of(2026, 11, 1);
    private static final LocalDate DECEMBER = NOVEMBER.plusMonths(1);
    private static final Instant STARTS_AT = NOVEMBER.atStartOfDay(SEOUL).toInstant();
    private static final Instant EXPIRES_AT = DECEMBER.atStartOfDay(SEOUL).toInstant();

    private final LocalCheckoutSupport local;
    private final MerchantStoreService stores;
    private final CustomerService customers;
    private final CouponService coupons;

    public H2ExpiredCouponLoader(LocalCheckoutSupport local, MerchantStoreService stores,
            CustomerService customers, CouponService coupons) {
        this.local = local;
        this.stores = stores;
        this.customers = customers;
        this.coupons = coupons;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void run(ApplicationArguments args) throws Exception {
        if (!local.isH2()) return;
        MerchantStore store = stores.getByCode(MerchantStore.DEFAULT_STORE);
        if (!isDemoStore(store)) return;

        CouponPolicy policy = findPolicy(store).orElseGet(() -> createPolicy(store));
        for (Customer customer : customers.getListByStore(store)) {
            if (!customer.isAnonymous() && customer.getNick() != null && !customer.getNick().isBlank()) {
                coupons.issueExpiredSample(customer, policy);
            }
        }
    }

    public void issueToNewMember(Customer customer, MerchantStore store) {
        if (!local.isH2() || !isDemoStore(store)) return;
        findPolicy(store).ifPresent(policy -> coupons.issueExpiredSample(customer, policy));
    }

    private boolean isDemoStore(MerchantStore store) {
        return store != null && MerchantStore.DEFAULT_STORE.equals(store.getCode())
                && store.getCurrency() != null && "KRW".equals(store.getCurrency().getCode());
    }

    private Optional<CouponPolicy> findPolicy(MerchantStore store) {
        return coupons.policies(store.getId()).stream()
                .filter(policy -> NAME.equals(policy.getName()) && EXPIRES_AT.equals(policy.getEndsAt()))
                .findFirst();
    }

    private CouponPolicy createPolicy(MerchantStore store) {
        CouponPolicy policy = new CouponPolicy();
        policy.setName(NAME);
        policy.setDiscountAmount(new BigDecimal("3000"));
        policy.setMinimumAmount(BigDecimal.ZERO);
        policy.setValidDays((int) ChronoUnit.DAYS.between(NOVEMBER, DECEMBER));
        policy.setStartsAt(STARTS_AT);
        policy.setEndsAt(EXPIRES_AT);
        return coupons.savePolicy(store, null, policy);
    }
}
