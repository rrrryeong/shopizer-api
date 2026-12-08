package com.salesmanager.test.coupon;

import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import com.salesmanager.core.business.constants.ShippingConstants;
import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.repositories.order.OrderRepository;
import com.salesmanager.core.business.services.coupon.CouponService;
import com.salesmanager.core.business.services.order.OrderServiceImpl;
import com.salesmanager.core.business.services.order.ordertotal.OrderTotalService;
import com.salesmanager.core.business.services.payments.PaymentService;
import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.business.services.shipping.ShippingServiceImpl;
import com.salesmanager.core.business.services.shoppingcart.ShoppingCartService;
import com.salesmanager.core.business.services.system.MerchantConfigurationService;
import com.salesmanager.core.business.services.tax.TaxService;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.coupon.CouponAttempt;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.*;
import com.salesmanager.core.model.order.orderproduct.OrderProduct;
import com.salesmanager.core.model.payments.Payment;
import com.salesmanager.core.model.reference.currency.Currency;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.core.model.shoppingcart.*;
import com.salesmanager.core.model.shipping.ShippingSummary;
import com.salesmanager.core.model.system.MerchantConfiguration;
import com.salesmanager.core.model.tax.TaxItem;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class CouponOrderFlowTest {
    private OrderServiceImpl service;
    private CouponService coupons;
    private PaymentService payments;
    private OrderRepository repository;
    private MerchantStore store;
    private Customer customer;
    private OrderSummary input;
    private Order order;
    private ShoppingCart cart;
    private Language language;
    private TaxService taxes;
    private MerchantConfigurationService merchantConfigurations;

    @BeforeEach void setup() throws Exception {
        repository = mock(OrderRepository.class); service = new OrderServiceImpl(repository);
        coupons = mock(CouponService.class); payments = mock(PaymentService.class); taxes = mock(TaxService.class);
        ShoppingCartService carts = mock(ShoppingCartService.class); ProductService products = mock(ProductService.class);
        OrderTotalService variations = mock(OrderTotalService.class);
        merchantConfigurations = mock(MerchantConfigurationService.class);
        ShippingServiceImpl shipping = new ShippingServiceImpl();
        ReflectionTestUtils.setField(shipping, "merchantConfigurationService", merchantConfigurations);
        ReflectionTestUtils.setField(service, "shippingService", shipping);
        ReflectionTestUtils.setField(service, "couponService", coupons);
        ReflectionTestUtils.setField(service, "paymentService", payments);
        ReflectionTestUtils.setField(service, "shoppingCartService", carts);
        ReflectionTestUtils.setField(service, "productService", products);
        ReflectionTestUtils.setField(service, "taxService", taxes);
        ReflectionTestUtils.setField(service, "orderTotalService", variations);
        when(variations.findOrderTotalVariation(any(), any(), any(), any())).thenReturn(new RebatesOrderTotalVariation());
        when(coupons.discount(anyString(), any(), anyLong(), any(), any())).thenReturn(new BigDecimal("5.00"));
        CouponAttempt attempt = new CouponAttempt(); attempt.setRequestKey("test-attempt");
        when(coupons.reserve(any(), any(), any(), any())).thenReturn(attempt);
        store = new MerchantStore(); store.setId(1); language = new Language("en"); store.setDefaultLanguage(language);
        Currency currency = new Currency(); currency.setCurrency(java.util.Currency.getInstance("USD")); store.setCurrency(currency);
        customer = new Customer(); customer.setId(10L); customer.setMerchantStore(store);
        input = new OrderSummary(); input.setCustomerCouponId("coupon-id"); input.setCouponAttemptKey("test-attempt"); input.setCouponCartCode("cart");
        ShoppingCartItem a = item(1, "SKU-A", "10.00", 2); ShoppingCartItem b = item(2, "SKU-B", "10.00", 1);
        input.setProducts(new ArrayList<>(Arrays.asList(b, a)));
        cart = new ShoppingCart(); cart.setCustomerId(10L); cart.setMerchantStore(store); cart.setShoppingCartCode("cart");
        cart.setCustomerCouponId("coupon-id"); cart.setLineItems(new HashSet<>(input.getProducts()));
        when(carts.getByCode("cart", store)).thenReturn(cart);
        when(products.getBySku(anyString(), eq(store), eq(language))).thenAnswer(call -> {
            Product p = new Product(); p.setSku(call.getArgument(0)); return p;
        });
        order = new Order(); order.setMerchant(store); order.setCustomerId(10L); order.setShoppingCartCode("cart");
        order.setOrderProducts(new LinkedHashSet<>());
        for (ShoppingCartItem item : Arrays.asList(b, a)) {
            OrderProduct p = new OrderProduct(); p.setShoppingCartItemId(item.getId()); p.setSku(item.getSku());
            p.setOneTimeCharge(item.getItemPrice()); p.setProductQuantity(item.getQuantity()); order.getOrderProducts().add(p);
        }
        when(repository.saveAndFlush(any(Order.class))).thenAnswer(call -> { Order o = call.getArgument(0); o.setId(100L); return o; });
    }
    private ShoppingCartItem item(long id, String sku, String price, int qty) {
        ShoppingCartItem i = new ShoppingCartItem(); i.setId(id); i.setSku(sku); i.setItemPrice(new BigDecimal(price)); i.setQuantity(qty); return i;
    }
    private OrderTotalSummary totals() throws Exception {
        OrderTotalSummary total = service.caculateOrderTotal(input, customer, store, language); order.setTotal(total.getTotal()); return total;
    }
    @Test void fixedDiscountIsAppliedOnceAndTaxReceivesAllocatedDiscounts() throws Exception {
        when(taxes.calculateTax(any(), any(), any(), any())).thenAnswer(call -> {
            OrderSummary summary = call.getArgument(0);
            BigDecimal taxable = BigDecimal.ZERO;
            for (ShoppingCartItem i : summary.getProducts()) taxable = taxable.add(i.getItemPrice().multiply(BigDecimal.valueOf(i.getQuantity()))
                    .subtract(summary.getCouponAllocations().getOrDefault(i, BigDecimal.ZERO)));
            TaxItem tax = new TaxItem(); tax.setItemPrice(taxable.multiply(new BigDecimal("0.10"))); tax.setLabel("tax");
            return Arrays.asList(tax);
        });
        OrderTotalSummary total = totals();
        assertEquals(0, new BigDecimal("25").compareTo(total.getSubTotal()));
        assertEquals(0, new BigDecimal("27.5").compareTo(total.getTotal()));
        assertEquals(1, total.getTotals().stream().filter(t -> "coupon".equals(t.getModule())).count());
        service.processOrder(order, customer, input.getProducts(), total, new Payment(), store);
        assertEquals(new BigDecimal("1.66"), order.getOrderProducts().iterator().next().getCouponDiscount());
        assertEquals(0, new BigDecimal("5").compareTo(order.getOrderProducts().stream().map(OrderProduct::getCouponDiscount).reduce(BigDecimal.ZERO, BigDecimal::add)));
        verify(coupons).completeAfterCommit(anyString(), eq(order));
    }

    @Test void flatRateUsesMerchandiseBeforeCouponsAndRecalculatesAfterCartChanges() throws Exception {
        MerchantConfiguration policy = new MerchantConfiguration();
        policy.setActive(true);
        policy.setValue("{\"fee\":3,\"freeShippingMinimum\":30}");
        when(merchantConfigurations.getMerchantConfiguration(ShippingConstants.FLAT_RATE_CONFIGURATION, store))
                .thenReturn(policy);

        OrderTotalSummary atMinimum = totals();
        assertTrue(input.getShippingSummary().isFreeShipping());
        assertEquals(0, new BigDecimal("25").compareTo(atMinimum.getTotal()));

        input.getProducts().stream().filter(item -> "SKU-B".equals(item.getSku())).findFirst().orElseThrow()
                .setItemPrice(new BigDecimal("9.00"));
        OrderTotalSummary belowMinimum = totals();
        ShippingSummary currentShipping = input.getShippingSummary();
        assertFalse(currentShipping.isFreeShipping());
        assertEquals(0, new BigDecimal("3").compareTo(currentShipping.getShipping()));
        assertEquals(0, new BigDecimal("27").compareTo(belowMinimum.getTotal()));
        assertEquals(1, belowMinimum.getTotals().stream().filter(t -> "shipping".equals(t.getModule())).count());
    }

    @Test void paymentTimeoutRetainsReservation() throws Exception {
        when(payments.processPayment(any(), any(), any(), any(), any())).thenThrow(new ServiceException(new java.net.SocketTimeoutException("uncertain")));
        assertThrows(ServiceException.class, () -> service.processOrder(order, customer, input.getProducts(), totals(), new Payment(), store));
        verify(coupons).failed(anyString(), eq(false)); verify(coupons, never()).completeAfterCommit(anyString(), any());
    }
    @Test void legacyIntegrationCode99IsNotTreatedAsDefiniteValidationFailure() throws Exception {
        com.salesmanager.core.modules.integration.IntegrationException failure = new com.salesmanager.core.modules.integration.IntegrationException("gateway uncertain");
        failure.setExceptionType(99);
        when(payments.processPayment(any(), any(), any(), any(), any())).thenThrow(failure);
        assertThrows(ServiceException.class, () -> service.processOrder(order, customer, input.getProducts(), totals(), new Payment(), store));
        verify(coupons).failed(anyString(), eq(false));
    }
    @Test void explicitDeclineReleasesReservation() throws Exception {
        when(payments.processPayment(any(), any(), any(), any(), any())).thenThrow(new ServiceException(ServiceException.EXCEPTION_PAYMENT_DECLINED));
        assertThrows(ServiceException.class, () -> service.processOrder(order, customer, input.getProducts(), totals(), new Payment(), store));
        verify(coupons).failed(anyString(), eq(true));
    }
    @Test void orderStorageFailureAfterPaymentStaysUncertain() throws Exception {
        when(repository.saveAndFlush(any(Order.class))).thenThrow(new IllegalStateException("database unavailable"));
        assertThrows(IllegalStateException.class, () -> service.processOrder(order, customer, input.getProducts(), totals(), new Payment(), store));
        verify(coupons).failed(anyString(), eq(false));
    }
    @Test void fullyDiscountedOrderDoesNotChargeTheGateway() throws Exception {
        when(coupons.discount(anyString(), any(), anyLong(), any(), any())).thenReturn(new BigDecimal("30.00"));
        OrderTotalSummary total = totals();
        assertEquals(0, total.getTotal().signum());
        service.processOrder(order, customer, input.getProducts(), total, new Payment(), store);
        verifyNoInteractions(payments);
        verify(coupons).completeAfterCommit(anyString(), eq(order));
    }
    @Test void ordersWithoutCouponsRetainExistingTotalAndNeverReserve() throws Exception {
        input.setCustomerCouponId(null); OrderTotalSummary total = totals();
        assertEquals(0, new BigDecimal("30").compareTo(total.getTotal()));
        service.processOrder(order, customer, input.getProducts(), total, new Payment(), store);
        verifyNoInteractions(coupons);
    }
}
