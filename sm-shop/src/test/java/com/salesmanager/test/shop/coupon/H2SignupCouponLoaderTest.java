package com.salesmanager.test.shop.coupon;

import java.math.BigDecimal;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.salesmanager.core.business.services.coupon.CouponService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.payments.LocalCheckoutSupport;
import com.salesmanager.core.model.coupon.CouponPolicy;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.currency.Currency;
import com.salesmanager.shop.init.data.H2SignupCouponLoader;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class H2SignupCouponLoaderTest {
    @Test void initializesTheRequestedActivePolicyAndDoesNotDuplicateIt() throws Exception {
        LocalCheckoutSupport local = mock(LocalCheckoutSupport.class); when(local.isH2()).thenReturn(true);
        MerchantStoreService stores = mock(MerchantStoreService.class);
        CouponService coupons = mock(CouponService.class);
        MerchantStore store = new MerchantStore(); store.setId(1);
        Currency krw = new Currency(); krw.setCurrency(java.util.Currency.getInstance("KRW")); store.setCurrency(krw);
        when(stores.getByCode(MerchantStore.DEFAULT_STORE)).thenReturn(store);
        when(coupons.policies(1)).thenReturn(Collections.emptyList());
        when(coupons.savePolicy(eq(store), isNull(), any())).thenAnswer(call -> call.getArgument(2));
        H2SignupCouponLoader loader = new H2SignupCouponLoader(local, stores, coupons);
        loader.run(null);
        ArgumentCaptor<CouponPolicy> policy = ArgumentCaptor.forClass(CouponPolicy.class);
        verify(coupons, times(2)).savePolicy(eq(store), isNull(), policy.capture());
        CouponPolicy basic = policy.getAllValues().get(0);
        CouponPolicy threshold = policy.getAllValues().get(1);
        assertEquals(new BigDecimal("3000"), basic.getDiscountAmount());
        assertEquals(BigDecimal.ZERO, basic.getMinimumAmount());
        assertEquals(new BigDecimal("5000"), threshold.getDiscountAmount());
        assertEquals(new BigDecimal("50000"), threshold.getMinimumAmount());
        assertEquals(30, basic.getValidDays());
        assertEquals(30, threshold.getValidDays());
        verify(coupons).activate(store, basic.getId(), true);
        verify(coupons).activate(store, threshold.getId(), true);
        when(coupons.policies(1)).thenReturn(policy.getAllValues());
        loader.run(null);
        verify(coupons, times(2)).savePolicy(eq(store), isNull(), any());
    }

    @Test void doesNotCreatePoliciesOutsideH2() throws Exception {
        MerchantStoreService stores = mock(MerchantStoreService.class);
        CouponService coupons = mock(CouponService.class);
        new H2SignupCouponLoader(mock(LocalCheckoutSupport.class), stores, coupons).run(null);
        verifyNoInteractions(stores, coupons);
    }
}
