package com.salesmanager.test.shop.coupon;

import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.salesmanager.core.business.services.coupon.CouponService;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.store.controller.customer.facade.CustomerFacade;
import com.salesmanager.shop.store.controller.customer.facade.CustomerFacadeImpl;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class CouponRegistrationTest {
    private CustomerFacade facade;
    private CouponService coupons;
    private JdbcTemplate jdbc;
    private MerchantStore store;
    private Language language;
    private PersistableCustomer request;
    @BeforeEach void setup() throws Exception {
        DataSource ds = new DriverManagerDataSource("jdbc:h2:mem:signup_" + java.util.UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        jdbc = new JdbcTemplate(ds); jdbc.execute("create table signup_account (id bigint primary key)"); jdbc.execute("create table signup_coupon (id bigint primary key)");
        CustomerService customers = mock(CustomerService.class); coupons = mock(CouponService.class);
        CustomerFacadeImpl target = spy(new CustomerFacadeImpl());
        ReflectionTestUtils.setField(target, "customerService", customers); ReflectionTestUtils.setField(target, "couponService", coupons);
        store = new MerchantStore(); store.setId(1); language = new Language("en"); request = new PersistableCustomer(); request.setUserName("new@example.com");
        Customer model = new Customer(); model.setMerchantStore(store);
        doReturn(model).when(target).getCustomerModel(request, store, language);
        doAnswer(call -> { assertTrue(TransactionSynchronizationManager.isActualTransactionActive()); jdbc.update("insert into signup_account values(1)"); model.setId(1L); return null; })
                .when(customers).saveOrUpdate(model);
        ProxyFactory proxy = new ProxyFactory(target); proxy.addAdvice(new TransactionInterceptor(new DataSourceTransactionManager(ds), new AnnotationTransactionAttributeSource()));
        facade = (CustomerFacade) proxy.getProxy();
    }
    @Test void signupPersistsAccountAndCouponInOneTransactionAndKeepsResponse() throws Exception {
        doAnswer(call -> { assertTrue(TransactionSynchronizationManager.isActualTransactionActive()); jdbc.update("insert into signup_coupon values(1)"); return null; })
                .when(coupons).issueSignup(any(), eq(store));
        assertSame(request, facade.registerCustomer(request, store, language));
        assertEquals(1L, request.getId()); assertEquals(1, jdbc.queryForObject("select count(*) from signup_account", Integer.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from signup_coupon", Integer.class));
    }
    @Test void couponStorageFailureRollsBackActualSignupTransaction() {
        doAnswer(call -> { jdbc.update("insert into signup_coupon values(1)"); throw new IllegalStateException("coupon unavailable"); })
                .when(coupons).issueSignup(any(), eq(store));
        assertThrows(IllegalStateException.class, () -> facade.registerCustomer(request, store, language));
        assertEquals(0, jdbc.queryForObject("select count(*) from signup_account", Integer.class));
        assertEquals(0, jdbc.queryForObject("select count(*) from signup_coupon", Integer.class));
    }
}
