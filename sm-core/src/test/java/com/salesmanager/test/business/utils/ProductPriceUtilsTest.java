package com.salesmanager.test.business.utils;

import static org.junit.Assert.assertEquals;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

import org.junit.Test;

import com.salesmanager.core.business.utils.ProductPriceUtils;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.country.Country;
import com.salesmanager.core.model.reference.currency.Currency;
import com.salesmanager.core.model.reference.language.Language;

public class ProductPriceUtilsTest {

    private final ProductPriceUtils prices = new ProductPriceUtils();

    @Test
    public void wonUsesKoreanSuffixAndNoDecimalPlaces() throws Exception {
        MerchantStore store = new MerchantStore();
        store.setCode("DEFAULT");
        store.setCurrency(currency("KRW"));
        store.setDefaultLanguage(new Language("ko"));
        Country country = new Country();
        country.setIsoCode("KR");
        store.setCountry(country);

        assertEquals("59,000원", prices.getStoreFormatedAmountWithCurrency(store, new BigDecimal("59000.00")));
        assertEquals("0원", prices.getStoreFormatedAmountWithCurrency(store, BigDecimal.ZERO));
    }

    @Test
    public void wonDisplayIsConsistentForOtherRequestLocales() throws Exception {
        assertEquals("1,234,567원", prices.getFormatedAmountWithCurrency(
                Locale.US, currency("KRW"), new BigDecimal("1234567")));
    }

    @Test
    public void otherCurrenciesKeepTheirExistingFormat() throws Exception {
        Currency cad = currency("CAD");
        BigDecimal amount = new BigDecimal("59.99");
        NumberFormat expected = NumberFormat.getCurrencyInstance(Locale.CANADA);
        expected.setCurrency(cad.getCurrency());
        assertEquals(expected.format(amount.doubleValue()),
                prices.getFormatedAmountWithCurrency(Locale.CANADA, cad, amount));
    }

    @Test
    public void absentAmountHasNoCurrencyLabel() throws Exception {
        assertEquals("", prices.getFormatedAmountWithCurrency(Locale.KOREA, currency("KRW"), null));
    }

    private Currency currency(String code) {
        Currency currency = new Currency();
        currency.setCurrency(java.util.Currency.getInstance(code));
        return currency;
    }
}
