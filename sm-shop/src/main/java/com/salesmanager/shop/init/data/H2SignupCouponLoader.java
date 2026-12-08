package com.salesmanager.shop.init.data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.DependsOn;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.salesmanager.core.business.services.coupon.CouponService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.payments.LocalCheckoutSupport;
import com.salesmanager.core.model.coupon.CouponPolicy;
import com.salesmanager.core.model.merchant.MerchantStore;

/** Supplies the welcome policy for the default local store, once. */
@Component
@Order(10)
@DependsOn("initializationLoader")
@ConditionalOnProperty(name = {"db.init.data", "db.init.signup-coupon"},
        havingValue = "true", matchIfMissing = true)
public class H2SignupCouponLoader implements ApplicationRunner {
    private static final Logger LOG = LoggerFactory.getLogger(H2SignupCouponLoader.class);
    private final LocalCheckoutSupport local;
    private final MerchantStoreService stores;
    private final CouponService coupons;

    public H2SignupCouponLoader(LocalCheckoutSupport local, MerchantStoreService stores, CouponService coupons) {
        this.local = local; this.stores = stores; this.coupons = coupons;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void run(ApplicationArguments args) throws Exception {
        if (!local.isH2()) return;
        MerchantStore store = stores.getByCode(MerchantStore.DEFAULT_STORE);
        if (store == null || store.getCurrency() == null || !"KRW".equals(store.getCurrency().getCode())) {
            LOG.warn("Signup coupon initialization skipped: default KRW store is required");
            return;
        }
        List<CouponPolicy> existing = coupons.policies(store.getId());
        initializePolicy(store, existing, "신규 가입 환영 쿠폰", "3000", "0");
        initializePolicy(store, existing, "5만원 이상 구매 쿠폰", "5000", "50000");
    }

    private void initializePolicy(MerchantStore store, List<CouponPolicy> existing, String name, String discount, String minimum) {
        if (existing.stream().anyMatch(policy -> name.equals(policy.getName()))) return;
        CouponPolicy policy = new CouponPolicy();
        policy.setName(name);
        policy.setDiscountAmount(new BigDecimal(discount));
        policy.setMinimumAmount(new BigDecimal(minimum));
        policy.setValidDays(30);
        policy.setStartsAt(Instant.parse("2020-01-01T00:00:00Z"));
        policy.setEndsAt(Instant.parse("2099-01-01T00:00:00Z"));
        CouponPolicy saved = coupons.savePolicy(store, null, policy);
        coupons.activate(store, saved.getId(), true);
        LOG.info("Signup coupon policy initialized: store={} name={} discount={} minimum={} validDays=30", store.getId(), name, discount, minimum);
    }
}
