package com.salesmanager.core.business.services.coupon;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import javax.persistence.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.data.domain.*;
import com.salesmanager.core.business.repositories.coupon.*;
import com.salesmanager.core.business.repositories.order.OrderRepository;
import com.salesmanager.core.model.coupon.*;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.OrderSummary;
import com.salesmanager.core.model.shoppingcart.ShoppingCart;

@Service
@Transactional
public class CouponService {
    private static final Logger LOG = LoggerFactory.getLogger(CouponService.class);
    private final CouponPolicyRepository policies;
    private final CustomerCouponRepository coupons;
    private final CouponAttemptRepository attempts;
    private final CouponHistoryRepository history;
    private final OrderRepository orders;
    @PersistenceContext private EntityManager em;

    public CouponService(CouponPolicyRepository policies, CustomerCouponRepository coupons,
            CouponAttemptRepository attempts, CouponHistoryRepository history, OrderRepository orders) {
        this.policies = policies; this.coupons = coupons; this.attempts = attempts;
        this.history = history; this.orders = orders;
    }

    public List<CouponPolicy> policies(Integer store) { return policies.findByStoreIdOrderByNameAsc(store); }
    public CouponPolicy policy(Integer store, String id) {
        CouponPolicy p = policies.findById(id).orElseThrow(() -> error("COUPON_POLICY_NOT_FOUND"));
        if (!store.equals(p.getStoreId())) throw error("COUPON_POLICY_NOT_FOUND");
        return p;
    }
    public CouponPolicy savePolicy(MerchantStore store, String id, CouponPolicy input) {
        em.find(MerchantStore.class, store.getId(), LockModeType.PESSIMISTIC_WRITE);
        int scale = scale(store);
        if (input.getName() == null || input.getName().trim().isEmpty() || input.getName().length() > 100
                || input.getDiscountAmount() == null || input.getDiscountAmount().signum() <= 0
                || input.getMinimumAmount() == null || input.getMinimumAmount().signum() < 0
                || input.getValidDays() == null || input.getValidDays() <= 0 || input.getValidDays() > 3650
                || input.getStartsAt() == null || input.getEndsAt() == null
                || !input.getStartsAt().isBefore(input.getEndsAt())) throw error("INVALID_COUPON_POLICY");
        for (BigDecimal amount : Arrays.asList(input.getDiscountAmount(), input.getMinimumAmount())) {
            if (amount.stripTrailingZeros().scale() > scale || amount.precision() - amount.scale() > 15)
                throw error("INVALID_CURRENCY_PRECISION");
        }
        CouponPolicy p = id == null ? new CouponPolicy() : policy(store.getId(), id);
        p.setStoreId(store.getId()); p.setCurrency(store.getCurrency().getCode());
        p.setName(input.getName().trim()); p.setDiscountAmount(input.getDiscountAmount());
        p.setMinimumAmount(input.getMinimumAmount()); p.setValidDays(input.getValidDays());
        p.setStartsAt(input.getStartsAt()); p.setEndsAt(input.getEndsAt());
        return policies.save(p);
    }
    public CouponPolicy activate(MerchantStore store, String id, boolean active) {
        em.find(MerchantStore.class, store.getId(), LockModeType.PESSIMISTIC_WRITE);
        CouponPolicy p = policy(store.getId(), id);
        p.setActive(active);
        return policies.save(p);
    }

    /** Must participate in the transaction which creates the self-service customer. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void issueSignup(Customer customer, MerchantStore store) {
        em.find(Customer.class, customer.getId(), LockModeType.PESSIMISTIC_WRITE);
        Instant now = Instant.now();
        for (CouponPolicy p : policies.findByStoreIdAndActiveTrue(store.getId())) {
            if (now.isBefore(p.getStartsAt()) || !now.isBefore(p.getEndsAt())) continue;
            issue(customer, p, "SIGNUP", now, now.plus(p.getValidDays(), ChronoUnit.DAYS));
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void issueExpiredSample(Customer customer, CouponPolicy policy) {
        if (customer.isAnonymous() || !policy.getStoreId().equals(customer.getMerchantStore().getId())
                || Instant.now().isBefore(policy.getEndsAt())) return;
        em.find(Customer.class, customer.getId(), LockModeType.PESSIMISTIC_WRITE);
        issue(customer, policy, "EXPIRY_TEST", policy.getStartsAt(), policy.getEndsAt());
    }

    private void issue(Customer customer, CouponPolicy policy, String reason, Instant issuedAt, Instant expiresAt) {
        if (coupons.existsByStoreIdAndCustomerIdAndPolicyIdAndReason(
                policy.getStoreId(), customer.getId(), policy.getId(), reason)) return;
        CustomerCoupon coupon = new CustomerCoupon();
        coupon.setStoreId(policy.getStoreId());
        coupon.setCustomerId(customer.getId());
        coupon.setPolicyId(policy.getId());
        coupon.setReason(reason);
        coupon.setName(policy.getName());
        coupon.setDiscountAmount(policy.getDiscountAmount());
        coupon.setMinimumAmount(policy.getMinimumAmount());
        coupon.setCurrency(policy.getCurrency());
        coupon.setIssuedAt(issuedAt);
        coupon.setExpiresAt(expiresAt);
        coupons.saveAndFlush(coupon);
        record(coupon, "ISSUED", null, null);
        LOG.info("Coupon issued store={} customer={} coupon={} reason={}",
                policy.getStoreId(), customer.getId(), coupon.getId(), reason);
    }

    public List<CustomerCoupon> mine(Integer store, Long customer) {
        return coupons.findByStoreIdAndCustomerIdOrderByIssuedAtDesc(store, customer);
    }
    public Page<CustomerCoupon> issued(Integer store, Pageable page) { return coupons.findByStoreId(store, page); }
    public Page<CouponHistory> history(Integer store, Pageable page) { return history.findByStoreIdOrderByCreatedAtDesc(store, page); }
    public Page<CouponAttempt> pending(Integer store, Pageable page) {
        return attempts.findByStoreIdAndStatusIn(store, Arrays.asList("UNKNOWN", "RESERVED"), page);
    }
    public CustomerCoupon owned(String id, Integer store, Long customer) {
        CustomerCoupon c = coupons.findById(id).orElseThrow(() -> error("COUPON_NOT_FOUND"));
        if (!store.equals(c.getStoreId()) || !Objects.equals(customer, c.getCustomerId())) throw error("COUPON_NOT_FOUND");
        return c;
    }
    public BigDecimal discount(String id, MerchantStore store, Long customer, BigDecimal subtotal, String promo) {
        if (promo != null && !promo.trim().isEmpty()) throw error("COUPON_PROMO_CONFLICT");
        CustomerCoupon c = owned(id, store.getId(), customer);
        requireAvailable(c);
        if (!store.getCurrency().getCode().equals(c.getCurrency())) throw error("COUPON_CURRENCY_MISMATCH");
        if (subtotal.compareTo(c.getMinimumAmount()) < 0 || subtotal.signum() <= 0) throw error("COUPON_MINIMUM_NOT_MET");
        return c.getDiscountAmount().min(subtotal).setScale(scale(store), java.math.RoundingMode.HALF_UP);
    }
    public void select(ShoppingCart cart, MerchantStore store, Long customer, String couponId) {
        ShoppingCart locked = em.find(ShoppingCart.class, cart.getId(), LockModeType.PESSIMISTIC_WRITE);
        requireCart(locked, store.getId(), customer);
        if (couponId != null) {
            requireAvailable(owned(couponId, store.getId(), customer));
            if (locked.getPromoCode() != null && !locked.getPromoCode().trim().isEmpty()) throw error("COUPON_PROMO_CONFLICT");
        }
        locked.setCustomerCouponId(couponId);
        cart.setCustomerCouponId(couponId);
    }

    private void requireAvailable(CustomerCoupon coupon) {
        String status = coupon.getEffectiveStatus();
        if ("EXPIRED".equals(status)) throw error("COUPON_EXPIRED");
        if (!"AVAILABLE".equals(status)) throw error("COUPON_NOT_AVAILABLE");
    }
    public void requireCart(ShoppingCart cart, Integer store, Long customer) {
        if (cart == null || !store.equals(cart.getMerchantStore().getId()) || customer == null
                || !customer.equals(cart.getCustomerId())) throw error("CART_NOT_OWNED");
        if (cart.getOrderId() != null) throw error("CART_ALREADY_ORDERED");
    }

    public Order completed(Integer store, Long customer, String cart, String key) {
        if (key == null) return null;
        CouponAttempt a = attempts.findByStoreIdAndRequestKey(store, key).orElse(null);
        if (a == null) return null;
        if (!Objects.equals(customer, a.getCustomerId()) || !Objects.equals(cart, a.getCartCode()))
            throw error("PAYMENT_ATTEMPT_CONFLICT");
        if ("COMPLETED".equals(a.getStatus()) || "RESTORED".equals(a.getStatus())) {
            Order order = orders.findOne(a.getOrderId(), store);
            if (order == null) throw error("PAYMENT_ATTEMPT_ORDER_MISSING");
            return order;
        }
        throw error("PAYMENT_ATTEMPT_" + a.getStatus());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public CouponAttempt reserve(OrderSummary summary, Customer customer, MerchantStore store, BigDecimal subtotal) {
        String key = summary.getCouponAttemptKey();
        if (key == null || !key.matches("[A-Za-z0-9_-]{8,100}")) throw error("PAYMENT_ATTEMPT_ID_REQUIRED");
        CustomerCoupon c = coupons.lockById(summary.getCustomerCouponId()).orElseThrow(() -> error("COUPON_NOT_FOUND"));
        discount(c.getId(), store, customer.getId(), subtotal, summary.getPromoCode());
        if (attempts.findByStoreIdAndRequestKey(store.getId(), key).isPresent()) throw error("PAYMENT_ATTEMPT_EXISTS");
        CouponAttempt a = new CouponAttempt();
        a.setStoreId(store.getId()); a.setCustomerId(customer.getId()); a.setCouponId(c.getId());
        a.setCartCode(summary.getCouponCartCode()); a.setRequestKey(key); a.setCreatedAt(Instant.now());
        attempts.saveAndFlush(a);
        c.setStatus("RESERVED"); c.setAttemptId(a.getId());
        record(c, "RESERVED", a.getId(), null);
        return a;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void failed(String attemptId, boolean definite) {
        finishFailure(attemptId, definite, null);
    }
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void resolveFailed(String attemptId, String evidence) {
        finishFailure(attemptId, true, evidence);
    }
    private void finishFailure(String attemptId, boolean definite, String evidence) {
        CouponAttempt initial = attempts.findById(attemptId).orElseThrow(() -> error("ATTEMPT_NOT_FOUND"));
        CustomerCoupon c = coupons.lockById(initial.getCouponId()).orElseThrow(() -> error("COUPON_NOT_FOUND"));
        CouponAttempt a = attempts.lockById(attemptId).orElseThrow(() -> error("ATTEMPT_NOT_FOUND"));
        if (!"RESERVED".equals(a.getStatus()) && !"UNKNOWN".equals(a.getStatus())) return;
        a.setStatus(definite ? "RELEASED" : "UNKNOWN");
        if (evidence != null) a.setNote(evidence);
        if (definite) { c.setStatus("AVAILABLE"); c.setAttemptId(null); }
        record(c, definite ? "RELEASED" : "UNKNOWN", a.getId(), null);
        LOG.warn("Coupon payment attempt store={} attempt={} status={}", a.getStoreId(), a.getId(), a.getStatus());
    }
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void complete(String attemptId, Order order) {
        finishComplete(attemptId, order, null);
    }
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void resolveCompleted(String attemptId, Order order, String evidence) {
        if (order.getOrderTotal().stream().noneMatch(t -> "coupon".equals(t.getModule()) &&
                attempt(order.getMerchant().getId(), attemptId).getCouponId().equals(t.getText()))) throw error("ORDER_HAS_NO_COUPON");
        finishComplete(attemptId, order, evidence);
    }
    private void finishComplete(String attemptId, Order order, String evidence) {
        CouponAttempt initial = attempts.findById(attemptId).orElseThrow(() -> error("ATTEMPT_NOT_FOUND"));
        CustomerCoupon c = coupons.lockById(initial.getCouponId()).orElseThrow(() -> error("COUPON_NOT_FOUND"));
        CouponAttempt a = attempts.lockById(attemptId).orElseThrow(() -> error("ATTEMPT_NOT_FOUND"));
        if ("COMPLETED".equals(a.getStatus()) && Objects.equals(order.getId(), a.getOrderId())) return;
        if (!a.getId().equals(c.getAttemptId())) throw error("PAYMENT_ATTEMPT_CONFLICT");
        if ((!"RESERVED".equals(a.getStatus()) && !"UNKNOWN".equals(a.getStatus()))
                || !Objects.equals(order.getCustomerId(), a.getCustomerId())
                || !Objects.equals(order.getMerchant().getId(), a.getStoreId())
                || !Objects.equals(order.getShoppingCartCode(), a.getCartCode())) throw error("PAYMENT_ATTEMPT_CONFLICT");
        a.setStatus("COMPLETED"); a.setOrderId(order.getId()); c.setStatus("USED");
        if (evidence != null) a.setNote(evidence);
        record(c, "USED", a.getId(), order.getId());
        // Cancellation/refund may have committed while order persistence was finishing.
        Order persisted = orders.findById(order.getId()).orElse(order);
        if (persisted.getStatus() == com.salesmanager.core.model.order.orderstatus.OrderStatus.CANCELED
                || (persisted.getStatus() == com.salesmanager.core.model.order.orderstatus.OrderStatus.REFUNDED
                && persisted.getTotal().signum() == 0)) restore(persisted);
    }
    /** Called only after a confirmed full cancellation or a persisted zero remaining paid balance. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void restore(Order order) {
        CouponAttempt initial = attempts.findByOrderId(order.getId()).orElse(null);
        if (initial == null) return;
        CustomerCoupon c = coupons.lockById(initial.getCouponId()).orElseThrow(() -> error("COUPON_NOT_FOUND"));
        CouponAttempt a = attempts.lockById(initial.getId()).orElseThrow(() -> error("ATTEMPT_NOT_FOUND"));
        if (!"COMPLETED".equals(a.getStatus())) return;
        a.setStatus("RESTORED");
        // An older order must never release a coupon reserved/used by a later order.
        if (a.getId().equals(c.getAttemptId())) {
            c.setStatus(Instant.now().isBefore(c.getExpiresAt()) ? "AVAILABLE" : "EXPIRED"); c.setAttemptId(null);
        }
        record(c, "RESTORED", a.getId(), order.getId());
    }
    public void completeAfterCommit(String attemptId, Order order) {
        Runnable completion = () -> {
            org.springframework.transaction.support.TransactionTemplate tx = new org.springframework.transaction.support.TransactionTemplate(transactionManager);
            tx.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            tx.execute(status -> { finishComplete(attemptId, order, null); return null; });
        };
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                new org.springframework.transaction.support.TransactionSynchronization() {
                    @Override public void afterCommit() {
                        try { completion.run(); }
                        catch (RuntimeException e) { LOG.error("Coupon completion requires reconciliation attempt=" + attemptId + " order=" + order.getId(), e); }
                    }
                });
        } else completion.run();
    }
    public void restoreAfterCommit(Order order) {
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                new org.springframework.transaction.support.TransactionSynchronization() {
                    @Override public void afterCommit() {
                        try { restoreInNewTransaction(order); }
                        catch (RuntimeException e) { LOG.error("Coupon restoration requires reconciliation order=" + order.getId(), e); }
                    }
                });
        } else restoreInNewTransaction(order);
    }
    private void restoreInNewTransaction(Order order) {
        // A separate transaction prevents writes through the completed order transaction.
        org.springframework.transaction.support.TransactionTemplate tx = new org.springframework.transaction.support.TransactionTemplate(transactionManager);
        tx.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        tx.execute(status -> { restore(order); return null; });
    }
    @javax.inject.Inject private org.springframework.transaction.PlatformTransactionManager transactionManager;

    public CouponAttempt attempt(Integer store, String id) {
        CouponAttempt a = attempts.findById(id).orElseThrow(() -> error("ATTEMPT_NOT_FOUND"));
        if (!store.equals(a.getStoreId())) throw error("ATTEMPT_NOT_FOUND");
        return a;
    }
    public static int scale(MerchantStore store) {
        return Math.max(0, store.getCurrency().getCurrency().getDefaultFractionDigits());
    }
    private void record(CustomerCoupon c, String action, String attempt, Long order) {
        CouponHistory h = new CouponHistory(); h.setStoreId(c.getStoreId()); h.setCouponId(c.getId());
        h.setAction(action); h.setAttemptId(attempt); h.setOrderId(order); h.setCreatedAt(Instant.now()); history.save(h);
    }
    private static CouponException error(String code) { return new CouponException(code); }
}
