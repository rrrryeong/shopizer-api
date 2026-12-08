package com.salesmanager.shop.init.data;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.regex.Pattern;

import org.h2.tools.Csv;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.DependsOn;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.payments.LocalCheckoutSupport;
import com.salesmanager.core.business.services.reference.country.CountryService;
import com.salesmanager.core.business.services.reference.language.LanguageService;
import com.salesmanager.core.business.services.reference.zone.ZoneService;
import com.salesmanager.core.model.common.Billing;
import com.salesmanager.core.model.common.Delivery;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.country.Country;
import com.salesmanager.core.model.reference.zone.Zone;
import com.salesmanager.shop.store.controller.customer.facade.CustomerFacade;

/** Imports local accounts from an explicitly configured H2 customer seed file. */
@Component
@Order(20)
@DependsOn("initializationLoader")
@ConditionalOnProperty(name = "db.init.data", havingValue = "true", matchIfMissing = true)
public class H2SampleCustomerLoader implements ApplicationRunner {
    private static final Logger LOG = LoggerFactory.getLogger(H2SampleCustomerLoader.class);
    private static final Pattern BCRYPT = Pattern.compile("\\$2[aby]\\$[0-9]{2}\\$[./A-Za-z0-9]{53}");

    private final String seedFile;
    private final LocalCheckoutSupport local;
    private final MerchantStoreService stores;
    private final CustomerService customers;
    private final CustomerFacade customerFacade;
    private final LanguageService languages;
    private final CountryService countries;
    private final ZoneService zones;

    public H2SampleCustomerLoader(Environment environment, LocalCheckoutSupport local,
            MerchantStoreService stores, CustomerService customers,
            CustomerFacade customerFacade, LanguageService languages, CountryService countries, ZoneService zones) {
        this.seedFile = environment.getProperty("db.init.customer-seed-file", "");
        this.local = local;
        this.stores = stores;
        this.customers = customers;
        this.customerFacade = customerFacade;
        this.languages = languages;
        this.countries = countries;
        this.zones = zones;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void run(ApplicationArguments args) throws Exception {
        if (!StringUtils.hasText(seedFile) || !local.isH2()) {
            return;
        }

        int created = 0;
        int skipped = 0;
        try (ResultSet rows = new Csv().read(seedFile, null, "UTF-8")) {
            while (rows.next()) {
                MerchantStore store = stores.getByCode(rows.getString("STORE_CODE"));
                String username = rows.getString("CUSTOMER_NICK");
                if (store == null || !StringUtils.hasText(username)) {
                    throw new IllegalArgumentException("Customer seed row requires a known store and a username");
                }
                if (customers.getByNick(username, store.getId()) != null) {
                    skipped++;
                    continue;
                }

                Customer customer = readCustomer(rows, store, username);
                customerFacade.setCustomerModelDefaultProperties(customer, store);
                customers.saveOrUpdate(customer);
                created++;
            }
        }
        LOG.info("H2 customer seed: created {}, skipped {} existing accounts", created, skipped);
    }

    private Customer readCustomer(ResultSet row, MerchantStore store, String username)
            throws SQLException, ServiceException {
        String passwordHash = row.getString("PASSWORD_HASH");
        if (passwordHash == null || !BCRYPT.matcher(passwordHash).matches()) {
            throw new IllegalArgumentException("Customer seed row requires an existing BCrypt hash");
        }

        Customer customer = new Customer();
        customer.setMerchantStore(store);
        customer.setNick(username);
        customer.setEmailAddress(row.getString("CUSTOMER_EMAIL_ADDRESS"));
        customer.setPassword(passwordHash);
        customer.setDefaultLanguage(languages.getByCode(row.getString("LANGUAGE_CODE")));
        if (customer.getDefaultLanguage() == null) {
            throw new IllegalArgumentException("Customer seed row requires a known language");
        }
        String gender = row.getString("CUSTOMER_GENDER");
        if (gender != null) {
            customer.setGender(CustomerGender.valueOf(gender));
        }
        customer.setDateOfBirth(row.getTimestamp("CUSTOMER_DOB"));
        customer.setCompany(row.getString("CUSTOMER_COMPANY"));
        customer.setBilling(readBilling(row));
        customer.setDelivery(readDelivery(row));
        return customer;
    }

    private Billing readBilling(ResultSet row) throws SQLException, ServiceException {
        Billing billing = new Billing();
        billing.setFirstName(row.getString("BILLING_FIRST_NAME"));
        billing.setLastName(row.getString("BILLING_LAST_NAME"));
        billing.setCompany(row.getString("BILLING_COMPANY"));
        billing.setAddress(row.getString("BILLING_STREET_ADDRESS"));
        billing.setCity(row.getString("BILLING_CITY"));
        billing.setPostalCode(row.getString("BILLING_POSTCODE"));
        billing.setTelephone(row.getString("BILLING_TELEPHONE"));
        billing.setState(row.getString("BILLING_STATE"));
        billing.setLongitude(row.getString("LONGITUDE"));
        billing.setLatitude(row.getString("LATITUDE"));
        billing.setCountry(country(row.getString("BILLING_COUNTRY")));
        if (billing.getCountry() == null) {
            throw new IllegalArgumentException("Customer seed row requires a billing country");
        }
        billing.setZone(zone(row.getString("BILLING_ZONE")));
        return billing;
    }

    private Delivery readDelivery(ResultSet row) throws SQLException, ServiceException {
        Delivery delivery = new Delivery();
        delivery.setFirstName(row.getString("DELIVERY_FIRST_NAME"));
        delivery.setLastName(row.getString("DELIVERY_LAST_NAME"));
        delivery.setCompany(row.getString("DELIVERY_COMPANY"));
        delivery.setAddress(row.getString("DELIVERY_STREET_ADDRESS"));
        delivery.setCity(row.getString("DELIVERY_CITY"));
        delivery.setPostalCode(row.getString("DELIVERY_POSTCODE"));
        delivery.setTelephone(row.getString("DELIVERY_TELEPHONE"));
        delivery.setState(row.getString("DELIVERY_STATE"));
        delivery.setCountry(country(row.getString("DELIVERY_COUNTRY")));
        delivery.setZone(zone(row.getString("DELIVERY_ZONE")));
        return delivery;
    }

    private Country country(String code) throws ServiceException {
        if (code == null) {
            return null;
        }
        Country country = countries.getByCode(code);
        if (country == null) {
            throw new IllegalArgumentException("Customer seed row refers to an unknown country");
        }
        return country;
    }

    private Zone zone(String code) {
        if (code == null) {
            return null;
        }
        Zone zone = zones.getByCode(code);
        if (zone == null) {
            throw new IllegalArgumentException("Customer seed row refers to an unknown zone");
        }
        return zone;
    }
}
