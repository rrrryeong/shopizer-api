package com.salesmanager.test.shop.coupon;

import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.reference.country.CountryService;
import com.salesmanager.core.model.common.Billing;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.country.Country;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.populator.customer.PersistableCustomerShippingAddressPopulator;
import com.salesmanager.shop.store.controller.customer.facade.CustomerFacadeImpl;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CustomerAddressUpdateTest {
    private Address address() {
        Address address = new Address(); address.setCountry("KR"); address.setPostalCode("04524");
        address.setStateProvince("서울"); address.setCity("서울"); address.setAddress("테스트로 1");
        return address;
    }

    @Test void koreanAddressUsesCountryCodeWhenTranslationMapHasNoCountry() throws Exception {
        CustomerFacadeImpl facade = new CustomerFacadeImpl();
        CustomerService customers = mock(CustomerService.class);
        CountryService countries = mock(CountryService.class);
        ReflectionTestUtils.setField(facade, "customerService", customers);
        ReflectionTestUtils.setField(facade, "countryService", countries);
        Customer customer = new Customer(); customer.setId(1L); customer.setBilling(new Billing());
        Language ko = new Language("ko"); Country kr = new Country();
        MerchantStore store = new MerchantStore(); store.setDefaultLanguage(ko);
        when(customers.getById(1L)).thenReturn(customer);
        when(countries.getCountriesMap(ko)).thenReturn(Collections.emptyMap());
        when(countries.getByCode("KR")).thenReturn(kr);
        Address address = address(); address.setBillingAddress(true);
        facade.updateAddress(1L, store, address, ko);
        assertSame(kr, customer.getBilling().getCountry());
        verify(customers).saveOrUpdate(customer);
    }

    @Test void provinceNeverOverwritesShippingPostalCode() throws Exception {
        Customer customer = new Customer();
        PersistableCustomerShippingAddressPopulator populator = new PersistableCustomerShippingAddressPopulator();
        Address address = address();
        populator.populate(address, customer, new MerchantStore(), new Language("ko"));
        assertEquals("04524", customer.getDelivery().getPostalCode());
        assertEquals("서울", customer.getDelivery().getState());
        populator.populate(address, customer, new MerchantStore(), new Language("ko"));
        assertEquals("04524", customer.getDelivery().getPostalCode());
        assertEquals("서울", customer.getDelivery().getState());
    }
}
