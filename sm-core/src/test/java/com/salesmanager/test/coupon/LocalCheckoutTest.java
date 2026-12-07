package com.salesmanager.test.coupon;

import java.math.BigDecimal;
import java.util.Collections;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.util.ReflectionTestUtils;
import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.payments.LocalCheckoutSupport;
import com.salesmanager.core.business.services.payments.PaymentServiceImpl;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;
import com.salesmanager.core.model.payments.Payment;
import com.salesmanager.core.model.payments.PaymentType;
import com.salesmanager.core.model.payments.Transaction;
import com.salesmanager.core.model.payments.TransactionType;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LocalCheckoutTest {
    private Payment payment() {
        Payment payment = new Payment();
        payment.setModuleName(LocalCheckoutSupport.MODULE);
        payment.setPaymentType(PaymentType.MONEYORDER);
        payment.setTransactionType(TransactionType.AUTHORIZECAPTURE);
        return payment;
    }

    @Test void h2ModeCanBeExplicitlyDisabled() {
        DataSource ds = new DriverManagerDataSource("jdbc:h2:mem:local_checkout", "sa", "");
        assertTrue(new LocalCheckoutSupport(ds, true).isAssumedPaidEnabled());
        assertFalse(new LocalCheckoutSupport(ds, false).isAssumedPaidEnabled());
    }

    @Test void completedPaymentUsesServerTotalWithoutExternalModuleConfiguration() throws Exception {
        PaymentServiceImpl service = new PaymentServiceImpl();
        LocalCheckoutSupport local = mock(LocalCheckoutSupport.class);
        when(local.isAssumedPaidEnabled()).thenReturn(true);
        ReflectionTestUtils.setField(service, "localCheckoutSupport", local);
        Order order = new Order(); order.setTotal(new BigDecimal("26000"));
        Transaction transaction = service.processPayment(new Customer(), new MerchantStore(), payment(), Collections.emptyList(), order);
        assertEquals(OrderStatus.PROCESSED, order.getStatus());
        assertEquals(new BigDecimal("26000"), transaction.getAmount());
        assertEquals(TransactionType.AUTHORIZECAPTURE, transaction.getTransactionType());
        assertEquals("true", transaction.getTransactionDetails().get("assumedPaid"));
    }

    @Test void assumedPaymentIsRejectedOutsideLocalMode() {
        PaymentServiceImpl service = new PaymentServiceImpl();
        ReflectionTestUtils.setField(service, "localCheckoutSupport", mock(LocalCheckoutSupport.class));
        Order order = new Order(); order.setTotal(BigDecimal.TEN);
        ServiceException failure = assertThrows(ServiceException.class, () ->
                service.processPayment(new Customer(), new MerchantStore(), payment(), Collections.emptyList(), order));
        assertEquals(ServiceException.EXCEPTION_VALIDATION, failure.getExceptionType());
        assertNull(order.getStatus());
    }
}
