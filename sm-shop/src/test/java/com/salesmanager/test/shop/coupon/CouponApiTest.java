package com.salesmanager.test.shop.coupon;

import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.*;
import com.salesmanager.core.business.services.coupon.CouponService;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.business.services.shoppingcart.ShoppingCartService;
import com.salesmanager.core.model.coupon.*;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.store.api.v1.coupon.*;
import com.salesmanager.shop.store.api.exception.*;
import com.salesmanager.shop.store.controller.shoppingCart.facade.ShoppingCartFacade;
import com.salesmanager.shop.utils.AuthorizationUtils;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CouponApiTest {
    private MockMvc mvc;
    private CouponService coupons;
    private AuthorizationUtils authorization;
    private CustomerService customers;
    private OrderService orders;
    private MerchantStore store;
    @BeforeEach void setup() {
        coupons = mock(CouponService.class); authorization = mock(AuthorizationUtils.class); customers = mock(CustomerService.class);
        orders = mock(OrderService.class); store = new MerchantStore(); store.setId(1); store.setCode("DEFAULT");
        Customer customer = new Customer(); customer.setId(10L); customer.setMerchantStore(store);
        when(customers.getByNick("alice", 1)).thenReturn(customer);
        when(authorization.authenticatedUser()).thenReturn("admin");
        CouponApi api = new CouponApi(coupons, customers, mock(ShoppingCartService.class), mock(ShoppingCartFacade.class), authorization, orders);
        mvc = MockMvcBuilders.standaloneSetup(api).setControllerAdvice(new CouponExceptionHandler(), new RestErrorHandler())
            .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                @Override public boolean supportsParameter(MethodParameter p) { return p.getParameterType() == MerchantStore.class || p.getParameterType() == Language.class; }
                @Override public Object resolveArgument(MethodParameter p, ModelAndViewContainer m, NativeWebRequest r, org.springframework.web.bind.support.WebDataBinderFactory b) {
                    return p.getParameterType() == MerchantStore.class ? store : new Language("en");
                }
            }).build();
    }
    @Test void myCouponsUsePrincipalAndStoreInsteadOfSuppliedCustomerId() throws Exception {
        when(coupons.mine(1, 10L)).thenReturn(Collections.emptyList());
        mvc.perform(get("/api/v1/auth/customer/coupons?customerId=99").principal(() -> "alice")).andExpect(status().isOk()).andExpect(content().json("[]"));
        verify(coupons).mine(1, 10L);
    }
    @Test void anonymousAndWrongStorePrincipalCannotReadCoupons() throws Exception {
        mvc.perform(get("/api/v1/auth/customer/coupons")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/auth/customer/coupons").principal(() -> "other-store-user")).andExpect(status().isUnauthorized());
        verifyNoInteractions(coupons);
    }
    @Test void adminPolicyAccessRequiresBothRoleAndStoreAuthorization() throws Exception {
        doThrow(new UnauthorizedException()).when(authorization).authorizeUser(eq("admin"), anyList(), eq(store));
        mvc.perform(get("/api/v1/private/coupon-policies")).andExpect(status().isUnauthorized());
        verifyNoInteractions(coupons);
    }
    @Test void ownershipFailuresHaveStableErrorCodes() throws Exception {
        doThrow(new CouponException("CART_NOT_OWNED")).when(coupons).requireCart(any(), eq(1), eq(10L));
        mvc.perform(put("/api/v1/auth/cart/foreign-cart/coupon").principal(() -> "alice")
                .contentType("application/json").content("{\"customerCouponId\":\"coupon-id\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CART_NOT_OWNED"));
        verify(coupons, never()).select(any(), any(), any(), any());
    }
    @Test void nullActivationIsRejected() throws Exception {
        mvc.perform(put("/api/v1/private/coupon-policies/policy/active").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
    }
    @Test void partialRefundStatusDoesNotPermitManualRestoration() throws Exception {
        Order order = new Order(); order.setId(1L); order.setStatus(OrderStatus.REFUNDED); order.setTotal(new java.math.BigDecimal("10"));
        when(orders.getOrder(1L, store)).thenReturn(order);
        mvc.perform(post("/api/v1/private/coupons/orders/1/restore")).andExpect(status().isConflict());
        verify(coupons, never()).restore(any());
        order.setTotal(java.math.BigDecimal.ZERO);
        mvc.perform(post("/api/v1/private/coupons/orders/1/restore")).andExpect(status().isNoContent());
        verify(coupons).restore(order);
    }
}
