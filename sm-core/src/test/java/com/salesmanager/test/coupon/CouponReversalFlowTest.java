package com.salesmanager.test.coupon;

import java.math.BigDecimal;
import java.util.*;
import javax.persistence.EntityManager;
import javax.persistence.LockModeType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import com.salesmanager.core.business.repositories.order.OrderRepository;
import com.salesmanager.core.business.services.coupon.CouponService;
import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.business.services.order.OrderServiceImpl;
import com.salesmanager.core.business.services.payments.PaymentServiceImpl;
import com.salesmanager.core.business.services.payments.TransactionService;
import com.salesmanager.core.modules.integration.payment.model.PaymentModule;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.OrderTotal;
import com.salesmanager.core.model.order.orderstatus.*;
import com.salesmanager.core.model.payments.Transaction;
import com.salesmanager.core.model.system.IntegrationConfiguration;
import com.salesmanager.core.model.system.IntegrationModule;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class CouponReversalFlowTest {
    private CouponService coupons;
    private PaymentServiceImpl payments;
    private Order order;
    private Customer customer;
    private MerchantStore store;
    private PaymentModule module;
    private OrderService orders;

    @BeforeEach void setup() throws Exception {
        coupons = mock(CouponService.class); orders = mock(OrderService.class);
        payments = spy(new PaymentServiceImpl()); module = mock(PaymentModule.class);
        ReflectionTestUtils.setField(payments, "couponService", coupons);
        ReflectionTestUtils.setField(payments, "orderService", orders);
        ReflectionTestUtils.setField(payments, "paymentModules", Collections.singletonMap("test", module));
        EntityManager em = mock(EntityManager.class); ReflectionTestUtils.setField(payments, "refundEntityManager", em);
        TransactionService transactions = mock(TransactionService.class);
        ReflectionTestUtils.setField(payments, "transactionService", transactions);
        order = new Order(); order.setId(10L); order.setTotal(new BigDecimal("25.00")); order.setPaymentModuleCode("test");
        OrderTotal total = new OrderTotal(); total.setModule(com.salesmanager.core.business.constants.Constants.OT_TOTAL_MODULE_CODE);
        total.setValue(order.getTotal()); order.getOrderTotal().add(total);
        customer = new Customer(); store = new MerchantStore(); store.setId(1);
        when(em.find(Order.class, 10L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(order);
        when(transactions.getRefundableTransaction(order)).thenReturn(new Transaction());
        when(module.refund(anyBoolean(), any(), any(), any(), any(), any(), any())).thenReturn(new Transaction());
        doReturn(Collections.singletonMap("test", new IntegrationConfiguration())).when(payments).getPaymentModulesConfigured(store);
        doReturn(new IntegrationModule()).when(payments).getPaymentMethodByCode(store, "test");
    }
    @Test void partialRefundDoesNotRestoreButCumulativeFullRefundDoes() throws Exception {
        payments.processRefund(order, customer, store, new BigDecimal("10"));
        verify(coupons, never()).restoreAfterCommit(any());
        assertEquals(0, new BigDecimal("15").compareTo(order.getTotal()));
        payments.processRefund(order, customer, store, new BigDecimal("15"));
        verify(coupons).restoreAfterCommit(order);
        assertEquals(0, BigDecimal.ZERO.compareTo(order.getTotal()));
    }
    @Test void refundsCannotExceedTheRemainingPaidBalance() throws Exception {
        payments.processRefund(order, customer, store, new BigDecimal("10"));
        assertThrows(com.salesmanager.core.business.exception.ServiceException.class,
                () -> payments.processRefund(order, customer, store, new BigDecimal("16")));
        verify(module, times(1)).refund(anyBoolean(), any(), any(), any(), any(), any(), any());
    }
    @Test void cancellationRestoresButARefundStatusByItselfDoesNot() throws Exception {
        OrderServiceImpl service = new OrderServiceImpl(mock(OrderRepository.class));
        ReflectionTestUtils.setField(service, "couponService", coupons);
        OrderStatusHistory partial = new OrderStatusHistory(); partial.setStatus(OrderStatus.REFUNDED);
        service.addOrderStatusHistory(order, partial);
        verify(coupons, never()).restoreAfterCommit(any());
        OrderStatusHistory cancellation = new OrderStatusHistory(); cancellation.setStatus(OrderStatus.CANCELED);
        service.addOrderStatusHistory(order, cancellation);
        verify(coupons).restoreAfterCommit(order);
    }
}
