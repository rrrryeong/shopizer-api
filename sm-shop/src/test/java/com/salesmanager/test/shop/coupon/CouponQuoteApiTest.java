package com.salesmanager.test.shop.coupon;

import javax.servlet.http.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.OrderSummary;
import com.salesmanager.core.model.order.OrderTotalSummary;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.core.model.shoppingcart.ShoppingCart;
import com.salesmanager.shop.store.api.v1.order.OrderTotalApi;
import com.salesmanager.shop.store.controller.shoppingCart.facade.ShoppingCartFacade;
import com.salesmanager.shop.utils.LabelUtils;
import com.salesmanager.core.business.services.catalog.pricing.PricingService;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class CouponQuoteApiTest {
    @Test void checkoutQuotesCarryTheSameMemberCouponAsTheCartAndFinalOrder() throws Exception {
        OrderTotalApi api = new OrderTotalApi(); OrderService orders = mock(OrderService.class); ShoppingCartFacade carts = mock(ShoppingCartFacade.class);
        CustomerService customers = mock(CustomerService.class);
        ReflectionTestUtils.setField(api, "orderService", orders); ReflectionTestUtils.setField(api, "shoppingCartFacade", carts);
        ReflectionTestUtils.setField(api, "customerService", customers); ReflectionTestUtils.setField(api, "messages", mock(LabelUtils.class));
        ReflectionTestUtils.setField(api, "pricingService", mock(PricingService.class));
        MerchantStore store = new MerchantStore(); store.setId(1); Language language = new Language("en");
        Customer customer = new Customer(); customer.setId(10L); when(customers.getByNick("alice", 1)).thenReturn(customer);
        ShoppingCart cart = new ShoppingCart(); cart.setCustomerId(10L); cart.setCustomerCouponId("coupon"); cart.setShoppingCartCode("cart");
        when(carts.getShoppingCartModel(1L, store)).thenReturn(cart); when(carts.getShoppingCartModel("cart", store)).thenReturn(cart);
        when(orders.caculateOrderTotal(any(OrderSummary.class), eq(customer), eq(store), eq(language))).thenReturn(new OrderTotalSummary());
        when(orders.caculateOrderTotal(any(OrderSummary.class), eq(store), eq(language))).thenReturn(new OrderTotalSummary());
        HttpServletRequest request = mock(HttpServletRequest.class); when(request.getUserPrincipal()).thenReturn(() -> "alice");
        assertNotNull(api.payment(1L, null, store, language, request, mock(HttpServletResponse.class)));
        assertNotNull(api.calculateTotal("cart", null, store, language, mock(HttpServletResponse.class)));
        ArgumentCaptor<OrderSummary> authenticated = ArgumentCaptor.forClass(OrderSummary.class);
        ArgumentCaptor<OrderSummary> publicQuote = ArgumentCaptor.forClass(OrderSummary.class);
        verify(orders).caculateOrderTotal(authenticated.capture(), eq(customer), eq(store), eq(language));
        verify(orders).caculateOrderTotal(publicQuote.capture(), eq(store), eq(language));
        assertEquals("coupon", authenticated.getValue().getCustomerCouponId());
        assertEquals("coupon", publicQuote.getValue().getCustomerCouponId());
        assertEquals(10L, publicQuote.getValue().getCouponCustomerId());
    }
}
