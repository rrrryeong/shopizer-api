package com.salesmanager.test.coupon;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import javax.persistence.*;
import javax.sql.DataSource;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.context.annotation.*;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.*;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.*;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.TransactionTemplate;
import com.salesmanager.core.business.repositories.coupon.*;
import com.salesmanager.core.business.repositories.order.OrderRepository;
import com.salesmanager.core.business.services.coupon.CouponService;
import com.salesmanager.core.model.coupon.*;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.OrderSummary;
import com.salesmanager.core.model.reference.country.Country;
import com.salesmanager.core.model.reference.currency.Currency;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.core.model.shoppingcart.ShoppingCart;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringJUnitConfig(CouponIntegrationTest.Config.class)
class CouponIntegrationTest {
    @Configuration @EnableTransactionManagement
    @EnableJpaRepositories(basePackageClasses = CouponPolicyRepository.class)
    static class Config {
        @Bean DataSource dataSource() { return new DriverManagerDataSource("jdbc:h2:mem:coupons;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=5000", "sa", ""); }
        @Bean LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource ds) {
            LocalContainerEntityManagerFactoryBean f = new LocalContainerEntityManagerFactoryBean();
            f.setDataSource(ds); f.setPackagesToScan("com.salesmanager.core.model");
            f.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            Properties p = new Properties(); p.setProperty("hibernate.hbm2ddl.auto", "create-drop");
            p.setProperty("hibernate.dialect", "org.hibernate.dialect.H2Dialect");
            p.setProperty("javax.persistence.validation.mode", "none");
            p.setProperty("hibernate.id.new_generator_mappings", "false"); f.setJpaProperties(p); return f;
        }
        @Bean PlatformTransactionManager transactionManager(EntityManagerFactory f) { return new JpaTransactionManager(f); }
        @Bean OrderRepository orderRepository() { return mock(OrderRepository.class); }
        @Bean CouponService couponService(CouponPolicyRepository p, CustomerCouponRepository c, CouponAttemptRepository a,
                CouponHistoryRepository h, OrderRepository o) { return new CouponService(p, c, a, h, o); }
    }
    @Autowired CouponService service;
    @Autowired CouponPolicyRepository policies;
    @Autowired CustomerCouponRepository coupons;
    @Autowired CouponAttemptRepository attempts;
    @SpyBean CouponHistoryRepository history;
    @Autowired PlatformTransactionManager manager;
    @PersistenceContext EntityManager em;
    private MerchantStore store;
    private Customer customer;
    private TransactionTemplate tx;

    @BeforeEach void setup() {
        reset(history);
        tx = new TransactionTemplate(manager);
        tx.execute(status -> {
            history.deleteAll(); attempts.deleteAll(); coupons.deleteAll(); policies.deleteAll();
            if (em.createQuery("select count(m) from MerchantStore m", Long.class).getSingleResult() == 0) {
                Country country = new Country("US"); em.persist(country);
                Language lang = new Language("en"); em.persist(lang);
                Currency currency = new Currency(); currency.setCurrency(java.util.Currency.getInstance("USD")); currency.setName("US Dollar"); em.persist(currency);
                MerchantStore m = new MerchantStore(); m.setCode("COUPON_TEST"); m.setStorename("Coupons");
                m.setStoreEmailAddress("store@example.com"); m.setCountry(country); m.setDefaultLanguage(lang); m.setCurrency(currency);
                em.persist(m);
            }
            store = em.createQuery("select m from MerchantStore m join fetch m.currency join fetch m.defaultLanguage join fetch m.country", MerchantStore.class).getSingleResult();
            customer = newCustomer(); em.persist(customer); em.flush(); return null;
        });
    }
    private Customer newCustomer() {
        Customer c = new Customer(); String email = UUID.randomUUID() + "@example.com";
        com.salesmanager.core.model.common.Billing billing = new com.salesmanager.core.model.common.Billing();
        billing.setCountry(store.getCountry()); billing.setFirstName("Coupon"); billing.setLastName("Tester"); c.setBilling(billing);
        c.setEmailAddress(email); c.setNick(email); c.setMerchantStore(store); c.setDefaultLanguage(store.getDefaultLanguage()); return c;
    }
    private CouponPolicy policy() {
        CouponPolicy p = new CouponPolicy(); p.setName("Welcome"); p.setDiscountAmount(new BigDecimal("5.00"));
        p.setMinimumAmount(new BigDecimal("10.00")); p.setValidDays(7);
        p.setStartsAt(Instant.now().minusSeconds(60)); p.setEndsAt(Instant.now().plusSeconds(3600));
        p = service.savePolicy(store, null, p); service.activate(store, p.getId(), true); return p;
    }
    private CustomerCoupon issue() {
        tx.execute(s -> { service.issueSignup(customer, store); return null; });
        return service.mine(store.getId(), customer.getId()).get(0);
    }
    private OrderSummary summary(CustomerCoupon coupon, String key) {
        OrderSummary s = new OrderSummary(); s.setCustomerCouponId(coupon.getId()); s.setCouponCartCode("test-cart"); s.setCouponAttemptKey(key); return s;
    }
    private Order order(long id) {
        Order o = new Order(); o.setId(id); o.setMerchant(store); o.setCustomerId(customer.getId()); o.setShoppingCartCode("test-cart"); return o;
    }
    @Test void issuesOnceAndSnapshotsPolicy() {
        CouponPolicy p = policy(); CustomerCoupon c = issue(); issue();
        assertEquals(1, service.mine(store.getId(), customer.getId()).size());
        p.setDiscountAmount(new BigDecimal("9.00")); service.savePolicy(store, p.getId(), p);
        service.activate(store, p.getId(), false);
        assertEquals(0, new BigDecimal("5").compareTo(service.discount(c.getId(), store, customer.getId(), new BigDecimal("20"), null)));
    }
    @Test void noIssuanceWithoutAnEligiblePolicy() {
        tx.execute(s -> { service.issueSignup(customer, store); return null; });
        assertTrue(service.mine(store.getId(), customer.getId()).isEmpty());
        CouponPolicy p = policy(); p.setStartsAt(Instant.now().plusSeconds(3600)); p.setEndsAt(Instant.now().plusSeconds(7200));
        service.savePolicy(store, p.getId(), p);
        tx.execute(s -> { service.issueSignup(customer, store); return null; });
        assertTrue(service.mine(store.getId(), customer.getId()).isEmpty());
    }
    @Test void expiredSampleIsIssuedOnceToMembersAndCannotReplaceASelectedCoupon() {
        policy();
        CustomerCoupon welcome = issue();
        Instant cutoff = Instant.ofEpochSecond(Instant.now().getEpochSecond() - 60);
        CouponPolicy input = new CouponPolicy();
        input.setName("Expired sample");
        input.setDiscountAmount(new BigDecimal("5.00"));
        input.setMinimumAmount(BigDecimal.ZERO);
        input.setValidDays(1);
        input.setStartsAt(cutoff.minusSeconds(86_400));
        input.setEndsAt(cutoff);
        CouponPolicy sample = service.savePolicy(store, null, input);
        Customer guest = newCustomer();
        guest.setAnonymous(true);
        ShoppingCart cart = tx.execute(status -> {
            em.persist(guest);
            em.flush();
            service.issueExpiredSample(guest, sample);
            service.issueExpiredSample(customer, sample);
            service.issueExpiredSample(customer, sample);
            ShoppingCart ownedCart = new ShoppingCart();
            ownedCart.setMerchantStore(store);
            ownedCart.setShoppingCartCode(UUID.randomUUID().toString());
            ownedCart.setCustomerId(customer.getId());
            ownedCart.setCustomerCouponId(welcome.getId());
            em.persist(ownedCart);
            return ownedCart;
        });

        assertTrue(service.mine(store.getId(), guest.getId()).isEmpty());
        List<CustomerCoupon> memberCoupons = service.mine(store.getId(), customer.getId());
        assertEquals(2, memberCoupons.size());
        CustomerCoupon expired = memberCoupons.stream().filter(c -> "EXPIRY_TEST".equals(c.getReason()))
                .findFirst().orElseThrow();
        assertEquals(cutoff, expired.getExpiresAt());
        assertEquals("EXPIRED", expired.getEffectiveStatus());
        assertEquals("COUPON_EXPIRED", assertThrows(CouponException.class,
                () -> service.select(cart, store, customer.getId(), expired.getId())).getCode());
        assertEquals(welcome.getId(), tx.execute(status ->
                em.find(ShoppingCart.class, cart.getId()).getCustomerCouponId()));
        assertEquals("COUPON_EXPIRED", assertThrows(CouponException.class,
                () -> service.discount(expired.getId(), store, customer.getId(), new BigDecimal("20"), null)).getCode());
    }
    @Test void issuesBothSignupCouponsOnceAndChecksTheThreshold() {
        policy();
        CouponPolicy threshold = new CouponPolicy(); threshold.setName("Threshold welcome");
        threshold.setDiscountAmount(new BigDecimal("5000")); threshold.setMinimumAmount(new BigDecimal("50000"));
        threshold.setValidDays(30); threshold.setStartsAt(Instant.now().minusSeconds(60));
        threshold.setEndsAt(Instant.now().plusSeconds(3600));
        threshold = service.savePolicy(store, null, threshold);
        service.activate(store, threshold.getId(), true);
        issue(); issue();
        List<CustomerCoupon> issued = service.mine(store.getId(), customer.getId());
        assertEquals(2, issued.size());
        CustomerCoupon additional = issued.stream().filter(c -> c.getMinimumAmount().compareTo(new BigDecimal("50000")) == 0).findFirst().orElseThrow();
        assertThrows(CouponException.class, () -> service.discount(additional.getId(), store, customer.getId(), new BigDecimal("49999"), null));
        assertEquals(0, service.discount(additional.getId(), store, customer.getId(), new BigDecimal("50000"), null).compareTo(new BigDecimal("5000")));
        assertEquals(30, java.time.temporal.ChronoUnit.DAYS.between(additional.getIssuedAt(), additional.getExpiresAt()));
    }
    @Test void issuanceFailureRollsBackCustomerCreation() {
        policy(); Customer c = newCustomer();
        doThrow(new IllegalStateException("storage failed")).when(history).save(any(CouponHistory.class));
        assertThrows(IllegalStateException.class, () -> tx.execute(s -> { em.persist(c); em.flush(); service.issueSignup(c, store); return null; }));
        assertNull(tx.execute(s -> em.find(Customer.class, c.getId())));
        assertTrue(service.mine(store.getId(), c.getId()).isEmpty());
    }
    @Test void bothPoliciesCanBeActiveAndConcurrentIssuanceDoesNotDuplicateCoupons() throws Exception {
        CouponPolicy first = policy(); service.activate(store, first.getId(), false);
        CouponPolicy second = service.savePolicy(store, null, first);
        ExecutorService pool = Executors.newFixedThreadPool(2); CountDownLatch gate = new CountDownLatch(1);
        try {
            List<Future<Boolean>> results = new ArrayList<>();
            for (String id : Arrays.asList(first.getId(), second.getId())) results.add(pool.submit(() -> {
                gate.await(); try { service.activate(store, id, true); return true; } catch (CouponException expected) { return false; }
            }));
            gate.countDown(); int successes = 0; for (Future<Boolean> result : results) if (result.get(10, TimeUnit.SECONDS)) successes++;
            assertEquals(2, successes);
            results.clear();
            for (int i = 0; i < 2; i++) results.add(pool.submit(() -> {
                tx.execute(s -> { service.issueSignup(customer, store); return null; }); return true;
            }));
            for (Future<Boolean> result : results) assertTrue(result.get(10, TimeUnit.SECONDS));
            assertEquals(2, service.mine(store.getId(), customer.getId()).size());
        } finally { pool.shutdownNow(); }
    }
    @Test void validatesOwnerStoreExpiryMinimumAndStackingAndCapsDiscount() {
        policy(); CustomerCoupon c = issue();
        assertThrows(CouponException.class, () -> service.owned(c.getId(), store.getId(), customer.getId() + 1));
        assertThrows(CouponException.class, () -> service.owned(c.getId(), store.getId() + 1, customer.getId()));
        assertThrows(CouponException.class, () -> service.discount(c.getId(), store, customer.getId(), new BigDecimal("9"), null));
        assertThrows(CouponException.class, () -> service.discount(c.getId(), store, customer.getId(), new BigDecimal("20"), "PROMO"));
        tx.execute(s -> { CustomerCoupon managed = em.find(CustomerCoupon.class, c.getId()); managed.setMinimumAmount(BigDecimal.ZERO); managed.setDiscountAmount(new BigDecimal("50")); return null; });
        assertEquals(0, new BigDecimal("2").compareTo(service.discount(c.getId(), store, customer.getId(), new BigDecimal("2"), null)));
        tx.execute(s -> { em.find(CustomerCoupon.class, c.getId()).setExpiresAt(Instant.now().minusSeconds(1)); return null; });
        assertThrows(CouponException.class, () -> service.discount(c.getId(), store, customer.getId(), new BigDecimal("20"), null));
    }
    @Test void parallelCheckoutReservesOnlyOnceAndNeverRepaysUnknownAttempt() throws Exception {
        policy(); CustomerCoupon c = issue(); ExecutorService pool = Executors.newFixedThreadPool(2); CountDownLatch gate = new CountDownLatch(1);
        try {
            List<Future<String>> results = new ArrayList<>();
            for (String key : Arrays.asList("attempt-one", "attempt-two")) results.add(pool.submit(() -> {
                gate.await(); try { return service.reserve(summary(c, key), customer, store, new BigDecimal("20")).getId(); }
                catch (CouponException expected) { return null; }
            }));
            gate.countDown(); List<String> success = new ArrayList<>();
            for (Future<String> result : results) { String id = result.get(10, TimeUnit.SECONDS); if (id != null) success.add(id); }
            assertEquals(1, success.size()); service.failed(success.get(0), false);
            CouponAttempt a = service.attempt(store.getId(), success.get(0));
            assertEquals("UNKNOWN", a.getStatus());
            assertThrows(CouponException.class, () -> service.completed(store.getId(), customer.getId(), "test-cart", a.getRequestKey()));
            assertThrows(CouponException.class, () -> service.reserve(summary(c, "attempt-three"), customer, store, new BigDecimal("20")));
            service.resolveFailed(a.getId(), "Provider confirms no charge");
            assertEquals("AVAILABLE", service.mine(store.getId(), customer.getId()).get(0).getStatus());
        } finally { pool.shutdownNow(); }
    }
    @Test void declineReleasesAndCompletedOrderRestoresOnlyOnce() {
        policy(); CustomerCoupon c = issue(); CouponAttempt declined = service.reserve(summary(c, "declined-attempt"), customer, store, new BigDecimal("20"));
        service.failed(declined.getId(), true); service.failed(declined.getId(), true);
        CouponAttempt a = service.reserve(summary(c, "success-attempt"), customer, store, new BigDecimal("20"));
        service.complete(a.getId(), order(100)); service.complete(a.getId(), order(100));
        assertEquals("USED", service.mine(store.getId(), customer.getId()).get(0).getStatus());
        service.restore(order(100)); service.restore(order(100));
        assertEquals("AVAILABLE", service.mine(store.getId(), customer.getId()).get(0).getStatus());
        CouponAttempt next = service.reserve(summary(c, "next-attempt"), customer, store, new BigDecimal("20"));
        service.restore(order(100));
        assertEquals("RESERVED", service.mine(store.getId(), customer.getId()).get(0).getStatus());
        service.failed(next.getId(), true);
    }
    @Test void completionAndRestorationWaitForOrderTransactionCommit() {
        policy(); CustomerCoupon c = issue(); CouponAttempt a = service.reserve(summary(c, "commit-attempt"), customer, store, new BigDecimal("20"));
        tx.execute(status -> { service.completeAfterCommit(a.getId(), order(102)); status.setRollbackOnly(); return null; });
        assertEquals("RESERVED", service.mine(store.getId(), customer.getId()).get(0).getStatus());
        service.completeAfterCommit(a.getId(), order(102));
        assertEquals("USED", service.mine(store.getId(), customer.getId()).get(0).getStatus());
        tx.execute(status -> { service.restoreAfterCommit(order(102)); status.setRollbackOnly(); return null; });
        assertEquals("USED", service.mine(store.getId(), customer.getId()).get(0).getStatus());
        service.restoreAfterCommit(order(102));
        assertEquals("AVAILABLE", service.mine(store.getId(), customer.getId()).get(0).getStatus());
    }
    @Test void expiredCouponDoesNotBecomeAvailableOnRestore() {
        policy(); CustomerCoupon c = issue(); CouponAttempt a = service.reserve(summary(c, "expired-attempt"), customer, store, new BigDecimal("20"));
        service.complete(a.getId(), order(101));
        tx.execute(s -> { em.find(CustomerCoupon.class, c.getId()).setExpiresAt(Instant.now().minusSeconds(1)); return null; });
        service.restore(order(101));
        assertEquals("EXPIRED", service.mine(store.getId(), customer.getId()).get(0).getStatus());
    }
}
