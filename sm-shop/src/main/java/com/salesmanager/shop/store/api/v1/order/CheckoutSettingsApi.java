package com.salesmanager.shop.store.api.v1.order;

import java.util.Collections;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import com.salesmanager.core.business.services.payments.LocalCheckoutSupport;

@RestController
public class CheckoutSettingsApi {
    private final LocalCheckoutSupport local;
    public CheckoutSettingsApi(LocalCheckoutSupport local) { this.local = local; }

    @GetMapping("/api/v1/checkout/settings")
    public Map<String, Boolean> settings() {
        return Collections.singletonMap("assumedPaid", local.isAssumedPaidEnabled());
    }
}
