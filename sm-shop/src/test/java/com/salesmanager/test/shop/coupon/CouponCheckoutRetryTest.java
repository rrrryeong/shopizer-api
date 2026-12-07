package com.salesmanager.test.shop.coupon;

import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import com.salesmanager.core.business.services.coupon.CouponService;
import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.business.services.shoppingcart.ShoppingCartService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.core.model.shoppingcart.ShoppingCart;
import com.salesmanager.shop.model.order.v1.PersistableOrder;
import com.salesmanager.shop.populator.order.PersistableOrderApiPopulator;
import com.salesmanager.shop.store.controller.order.facade.OrderFacadeImpl;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CouponCheckoutRetryTest {
    @Test void completedAttemptReturnsOriginalOrderBeforeRecalculationOrAnotherPayment() throws Exception {
        OrderFacadeImpl facade = new OrderFacadeImpl(); CouponService coupons = mock(CouponService.class);
        ShoppingCartService carts = mock(ShoppingCartService.class); OrderService orders = mock(OrderService.class);
        ReflectionTestUtils.setField(facade, "couponService", coupons); ReflectionTestUtils.setField(facade, "shoppingCartService", carts);
        ReflectionTestUtils.setField(facade, "orderService", orders); ReflectionTestUtils.setField(facade, "persistableOrderApiPopulator", mock(PersistableOrderApiPopulator.class));
        MerchantStore store = new MerchantStore(); store.setId(1); Customer customer = new Customer(); customer.setId(10L);
        ShoppingCart cart = new ShoppingCart(); cart.setCustomerCouponId("coupon"); cart.setShoppingCartCode("cart");
        when(carts.getById(1L, store)).thenReturn(cart);
        Order original = new Order(); original.setId(123L);
        when(coupons.completed(1, 10L, "cart", "same-attempt")).thenReturn(original);
        PersistableOrder request = new PersistableOrder(); request.setShoppingCartId(1L); request.setCustomerId(10L); request.setPaymentAttemptId("same-attempt");
        assertSame(original, facade.processOrder(request, customer, store, new Language("en"), Locale.ENGLISH));
        verifyNoInteractions(orders);
    }
}
