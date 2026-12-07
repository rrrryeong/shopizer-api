package com.salesmanager.test.shop.coupon;

import java.math.BigDecimal;
import java.util.Date;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import com.salesmanager.core.business.services.catalog.pricing.PricingService;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.business.services.payments.PaymentService;
import com.salesmanager.core.model.coupon.CouponException;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.payments.Transaction;
import com.salesmanager.core.model.reference.currency.Currency;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.store.api.v1.order.OrderPaymentApi;
import com.salesmanager.shop.utils.AuthorizationUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class CouponRefundApiTest {
    private OrderPaymentApi api;
    private PaymentService payments;
    private AuthorizationUtils auth;
    private MerchantStore store;
    private Order order;
    @BeforeEach void setup() throws Exception {
        api = new OrderPaymentApi(); payments = mock(PaymentService.class); auth = mock(AuthorizationUtils.class);
        OrderService orders = mock(OrderService.class); CustomerService customers = mock(CustomerService.class); PricingService prices = mock(PricingService.class);
        ReflectionTestUtils.setField(api, "paymentService", payments); ReflectionTestUtils.setField(api, "orderService", orders);
        ReflectionTestUtils.setField(api, "customerService", customers); ReflectionTestUtils.setField(api, "pricingService", prices); ReflectionTestUtils.setField(api, "authorizationUtils", auth);
        store = new MerchantStore(); store.setId(1); Currency currency = new Currency(); currency.setCurrency(java.util.Currency.getInstance("USD")); store.setCurrency(currency);
        order = new Order(); order.setId(1L); order.setCustomerId(10L); order.setTotal(new BigDecimal("25.00"));
        when(orders.getOrder(1L, store)).thenReturn(order); when(customers.getById(10L)).thenReturn(new Customer());
        when(auth.authenticatedUser()).thenReturn("admin");
        Transaction result = new Transaction(); result.setId(100L); result.setOrder(order); result.setTransactionDate(new Date());
        when(payments.processRefund(eq(order), any(), eq(store), any())).thenReturn(result);
    }
    @Test void existingRefundEndpointCallsTheRealRefundServiceForFullAndPartialAmounts() throws Exception {
        api.refundPayment(1L, store, new Language("en"), null);
        verify(payments).processRefund(eq(order), any(), eq(store), eq(new BigDecimal("25.00")));
        OrderPaymentApi.RefundRequest input = new OrderPaymentApi.RefundRequest(); input.amount = new BigDecimal("10.00");
        api.refundPayment(1L, store, new Language("en"), input);
        verify(payments).processRefund(eq(order), any(), eq(store), eq(new BigDecimal("10.00")));
        verify(auth, times(2)).authorizeUser(eq("admin"), anyList(), eq(store));
    }
    @Test void rejectsInvalidAmountsBeforeCallingAnyGateway() {
        OrderPaymentApi.RefundRequest input = new OrderPaymentApi.RefundRequest(); input.amount = new BigDecimal("25.01");
        assertThrows(CouponException.class, () -> api.refundPayment(1L, store, new Language("en"), input));
        input.amount = new BigDecimal("0.001");
        assertThrows(CouponException.class, () -> api.refundPayment(1L, store, new Language("en"), input));
        verifyNoInteractions(payments);
    }
}
