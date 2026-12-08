package com.salesmanager.shop.init.data;

import java.math.BigDecimal;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.DependsOn;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.payments.LocalCheckoutSupport;
import com.salesmanager.core.business.services.shipping.ShippingService;
import com.salesmanager.core.model.merchant.MerchantStore;

/** Sets the initial delivery rates for the default H2 store. */
@Component
@Order(5)
@DependsOn("initializationLoader")
@ConditionalOnProperty(name = {"db.init.data", "db.init.shipping-policy"},
        havingValue = "true", matchIfMissing = true)
public class H2ShippingPolicyLoader implements ApplicationRunner {
    private final LocalCheckoutSupport local;
    private final MerchantStoreService stores;
    private final ShippingService shipping;

    public H2ShippingPolicyLoader(LocalCheckoutSupport local, MerchantStoreService stores, ShippingService shipping) {
        this.local = local;
        this.stores = stores;
        this.shipping = shipping;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void run(ApplicationArguments args) throws Exception {
        if (!local.isH2()) {
            return;
        }

        MerchantStore store = stores.getByCode(MerchantStore.DEFAULT_STORE);
        if (store != null && store.getCurrency() != null && "KRW".equals(store.getCurrency().getCode())) {
            shipping.initializeFlatRate(store, new BigDecimal("3000"), new BigDecimal("30000"));
        }
    }
}
