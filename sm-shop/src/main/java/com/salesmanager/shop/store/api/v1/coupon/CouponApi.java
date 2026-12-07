package com.salesmanager.shop.store.api.v1.coupon;

import java.security.Principal;
import java.util.*;
import java.util.stream.Collectors;
import javax.validation.Valid;
import javax.validation.constraints.*;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import com.salesmanager.core.business.services.coupon.CouponService;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.business.services.shoppingcart.ShoppingCartService;
import com.salesmanager.core.model.coupon.*;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.core.model.shoppingcart.ShoppingCart;
import com.salesmanager.shop.constants.Constants;
import com.salesmanager.shop.model.coupon.*;
import com.salesmanager.shop.model.shoppingcart.ReadableShoppingCart;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.shop.store.controller.shoppingCart.facade.ShoppingCartFacade;
import com.salesmanager.shop.utils.AuthorizationUtils;
import io.swagger.annotations.Api;
import springfox.documentation.annotations.ApiIgnore;

@RestController
@RequestMapping("/api/v1")
@Api(tags = "Member coupons")
public class CouponApi {
    private final CouponService coupons;
    private final CustomerService customers;
    private final ShoppingCartService carts;
    private final ShoppingCartFacade cartFacade;
    private final AuthorizationUtils authorization;
    private final OrderService orders;
    public CouponApi(CouponService coupons, CustomerService customers, ShoppingCartService carts,
            ShoppingCartFacade cartFacade, AuthorizationUtils authorization, OrderService orders) {
        this.coupons = coupons; this.customers = customers; this.carts = carts;
        this.cartFacade = cartFacade; this.authorization = authorization; this.orders = orders;
    }
    private void admin(MerchantStore store) {
        authorization.authorizeUser(authorization.authenticatedUser(),
                Arrays.asList(Constants.GROUP_SUPERADMIN, Constants.GROUP_ADMIN, Constants.GROUP_ADMIN_RETAIL), store);
    }
    private Customer customer(Principal principal, MerchantStore store) {
        if (principal == null) throw new UnauthorizedException();
        Customer c = customers.getByNick(principal.getName(), store.getId());
        if (c == null || c.isAnonymous()) throw new UnauthorizedException();
        return c;
    }
    private Pageable page(int page, int count) {
        if (page < 0 || count < 1 || count > 100) throw new CouponException("INVALID_PAGE");
        return PageRequest.of(page, count);
    }
    @GetMapping("/private/coupon-policies")
    public List<CouponPolicy> policies(@ApiIgnore MerchantStore store) {
        admin(store); return coupons.policies(store.getId());
    }
    @GetMapping("/private/coupon-policies/{id}")
    public CouponPolicy policy(@PathVariable String id, @ApiIgnore MerchantStore store) {
        admin(store); return coupons.policy(store.getId(), id);
    }
    @PostMapping("/private/coupon-policies") @ResponseStatus(HttpStatus.CREATED)
    public CouponPolicy create(@Valid @RequestBody CouponPolicyRequest input, @ApiIgnore MerchantStore store) {
        admin(store); return coupons.savePolicy(store, null, input.toPolicy());
    }
    @PutMapping("/private/coupon-policies/{id}")
    public CouponPolicy update(@PathVariable String id, @Valid @RequestBody CouponPolicyRequest input, @ApiIgnore MerchantStore store) {
        admin(store); return coupons.savePolicy(store, id, input.toPolicy());
    }
    @PutMapping("/private/coupon-policies/{id}/active")
    public CouponPolicy active(@PathVariable String id, @Valid @RequestBody ActiveRequest input, @ApiIgnore MerchantStore store) {
        admin(store);
        if (input.active == null) throw new CouponException("INVALID_POLICY_ACTIVE");
        return coupons.activate(store, id, input.active);
    }
    @GetMapping("/auth/customer/coupons")
    public List<ReadableCustomerCoupon> mine(Principal principal, @ApiIgnore MerchantStore store,
            @RequestParam(required = false) String status) {
        Customer c = customer(principal, store);
        if (status != null && !Arrays.asList("AVAILABLE", "RESERVED", "USED", "EXPIRED").contains(status))
            throw new CouponException("INVALID_COUPON_STATUS");
        return coupons.mine(store.getId(), c.getId()).stream().map(ReadableCustomerCoupon::new)
                .filter(v -> status == null || status.equals(v.getStatus())).collect(Collectors.toList());
    }
    @PutMapping("/auth/cart/{code}/coupon")
    @Transactional(rollbackFor = Exception.class)
    public ReadableShoppingCart select(@PathVariable String code, @Valid @RequestBody SelectionRequest input,
            Principal principal, @ApiIgnore MerchantStore store, @ApiIgnore Language language) throws Exception {
        Customer c = customer(principal, store);
        if (input.customerCouponId == null || input.customerCouponId.trim().isEmpty() || input.customerCouponId.length() > 36)
            throw new CouponException("INVALID_COUPON_ID");
        ShoppingCart cart = carts.getByCode(code, store);
        coupons.requireCart(cart, store.getId(), c.getId());
        coupons.select(cart, store, c.getId(), input.customerCouponId);
        return cartFacade.getByCode(code, store, language);
    }
    @DeleteMapping("/auth/cart/{code}/coupon")
    @Transactional(rollbackFor = Exception.class)
    public ReadableShoppingCart remove(@PathVariable String code, Principal principal,
            @ApiIgnore MerchantStore store, @ApiIgnore Language language) throws Exception {
        Customer c = customer(principal, store);
        ShoppingCart cart = carts.getByCode(code, store);
        coupons.requireCart(cart, store.getId(), c.getId()); coupons.select(cart, store, c.getId(), null);
        return cartFacade.getByCode(code, store, language);
    }
    @GetMapping("/private/coupons")
    public Page<CustomerCoupon> issued(@ApiIgnore MerchantStore store,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int count) {
        admin(store); return coupons.issued(store.getId(), page(page, count));
    }
    @GetMapping("/private/coupon-history")
    public Page<CouponHistory> history(@ApiIgnore MerchantStore store,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int count) {
        admin(store); return coupons.history(store.getId(), page(page, count));
    }
    @GetMapping("/private/coupon-attempts")
    public Page<CouponAttempt> pending(@ApiIgnore MerchantStore store,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int count) {
        admin(store); return coupons.pending(store.getId(), page(page, count));
    }
    /** Operator must verify the provider result before submitting this audited resolution. */
    @PostMapping("/private/coupon-attempts/{id}/resolve")
    public CouponAttempt resolve(@PathVariable String id, @Valid @RequestBody ResolutionRequest input,
            @ApiIgnore MerchantStore store) {
        admin(store);
        if (input.evidence == null || input.evidence.trim().isEmpty() || input.evidence.length() > 255)
            throw new CouponException("INVALID_RESOLUTION_EVIDENCE");
        CouponAttempt a = coupons.attempt(store.getId(), id);
        if (!"UNKNOWN".equals(a.getStatus()) && !"RESERVED".equals(a.getStatus())) throw new CouponException("ATTEMPT_ALREADY_RESOLVED");
        if ("RELEASED".equals(input.status)) coupons.resolveFailed(id, input.evidence);
        else if ("COMPLETED".equals(input.status) && input.orderId != null) {
            Order order = orders.getOrder(input.orderId, store);
            if (order == null) throw new CouponException("ORDER_NOT_FOUND");
            coupons.resolveCompleted(id, order, input.evidence);
        } else throw new CouponException("INVALID_ATTEMPT_RESOLUTION");
        return coupons.attempt(store.getId(), id);
    }
    @PostMapping("/private/coupons/orders/{id}/restore")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restore(@PathVariable Long id, @ApiIgnore MerchantStore store) {
        admin(store);
        Order order = orders.getOrder(id, store);
        if (order == null) throw new CouponException("ORDER_NOT_FOUND");
        if (order.getStatus() != com.salesmanager.core.model.order.orderstatus.OrderStatus.CANCELED
                && !(order.getStatus() == com.salesmanager.core.model.order.orderstatus.OrderStatus.REFUNDED
                && order.getTotal().signum() == 0)) throw new CouponException("ORDER_NOT_FULLY_REVERSED");
        coupons.restore(order);
    }
    @ExceptionHandler({org.springframework.web.bind.MethodArgumentNotValidException.class,
            org.springframework.http.converter.HttpMessageNotReadableException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> invalidRequest(Exception failure) {
        return Collections.singletonMap("code", "INVALID_COUPON_REQUEST");
    }
    public static class ActiveRequest { @NotNull public Boolean active; }
    public static class SelectionRequest { @NotBlank @Size(max = 36) public String customerCouponId; }
    public static class ResolutionRequest {
        @NotBlank public String status;
        public Long orderId;
        @NotBlank @Size(max = 255) public String evidence;
    }
}
