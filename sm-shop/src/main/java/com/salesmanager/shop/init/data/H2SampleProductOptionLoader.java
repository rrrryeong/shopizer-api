package com.salesmanager.shop.init.data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.DependsOn;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.business.services.catalog.product.attribute.ProductAttributeService;
import com.salesmanager.core.business.services.catalog.product.attribute.ProductOptionService;
import com.salesmanager.core.business.services.catalog.product.attribute.ProductOptionValueService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.payments.LocalCheckoutSupport;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.attribute.ProductAttribute;
import com.salesmanager.core.model.catalog.product.attribute.ProductOption;
import com.salesmanager.core.model.catalog.product.attribute.ProductOptionDescription;
import com.salesmanager.core.model.catalog.product.attribute.ProductOptionType;
import com.salesmanager.core.model.catalog.product.attribute.ProductOptionValue;
import com.salesmanager.core.model.catalog.product.attribute.ProductOptionValueDescription;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;

/** Adds options to new and existing sample products in the default H2 store. */
@Component
@Order(1)
@DependsOn("initializationLoader")
@ConditionalOnProperty(name = {"db.init.data", "db.init.sample-products"},
        havingValue = "true", matchIfMissing = true)
public class H2SampleProductOptionLoader implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(H2SampleProductOptionLoader.class);
    private static final Map<String, List<Option>> OPTIONS = Map.ofEntries(
        Map.entry("SAMPLE_001", List.of(
            new Option("SHADE", "갓 색상", "아이보리", "오트밀"),
            new Option("LIGHT", "전구 색온도", "전구색 (2700K)", "주백색 (4000K)"))),
        Map.entry("SAMPLE_002", List.of(new Option("SIZE", "높이", "15cm", "22cm"))),
        Map.entry("SAMPLE_003", List.of(new Option("SIZE", "크기", "100 × 150cm", "140 × 200cm"))),
        Map.entry("SAMPLE_004", List.of(
            new Option("COLOR", "색상", "베이지", "올리브"),
            new Option("FILL", "구성", "커버만", "커버 + 솜"))),
        Map.entry("SAMPLE_005", List.of(new Option("DIAMETER", "지름", "40cm", "60cm"))),
        Map.entry("SAMPLE_006", List.of(new Option("WIDTH", "너비", "40cm", "60cm"))),
        Map.entry("SAMPLE_007", List.of(
            new Option("LENGTH", "길이", "180cm", "230cm"),
            new Option("COLOR", "색상", "내추럴", "오프화이트"))),
        Map.entry("SAMPLE_008", List.of(new Option("PRINT", "그림", "유칼립투스", "올리브 가지"))),
        Map.entry("SAMPLE_009", List.of(new Option("SCENT", "향", "시더우드", "라벤더", "무향"))),
        Map.entry("SAMPLE_010", List.of(new Option("SIZE", "크기", "소형", "중형", "대형")))
    );

    private final LocalCheckoutSupport database;
    private final MerchantStoreService stores;
    private final ProductService products;
    private final ProductOptionService options;
    private final ProductOptionValueService values;
    private final ProductAttributeService attributes;

    public H2SampleProductOptionLoader(LocalCheckoutSupport database, MerchantStoreService stores,
            ProductService products, ProductOptionService options, ProductOptionValueService values,
            ProductAttributeService attributes) {
        this.database = database;
        this.stores = stores;
        this.products = products;
        this.options = options;
        this.values = values;
        this.attributes = attributes;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void run(ApplicationArguments args) throws ServiceException {
        if (!database.isH2()) {
            return;
        }

        MerchantStore store = stores.getByCode(MerchantStore.DEFAULT_STORE);
        Language language = store.getDefaultLanguage();
        int created = 0;
        for (Map.Entry<String, List<Option>> entry : OPTIONS.entrySet()) {
            Product product = products.getBySku(entry.getKey(), store, language);
            int optionPosition = 0;
            for (Option definition : entry.getValue()) {
                ProductOption option = findOrCreateOption(product, language, definition, optionPosition++);
                for (int i = 0; i < definition.labels.size(); i++) {
                    ProductOptionValue value = findOrCreateValue(option, language, definition.labels.get(i), i);
                    boolean exists = product.getAttributes().stream().anyMatch(attribute ->
                            option.getId().equals(attribute.getProductOption().getId())
                            && value.getId().equals(attribute.getProductOptionValue().getId()));
                    if (!exists) {
                        ProductAttribute attribute = new ProductAttribute();
                        attribute.setProduct(product);
                        attribute.setProductOption(option);
                        attribute.setProductOptionValue(value);
                        attribute.setProductOptionSortOrder(i);
                        attribute.setProductAttributePrice(BigDecimal.ZERO);
                        attribute.setAttributeRequired(true);
                        attributes.saveOrUpdate(attribute);
                        created++;
                    }
                }
            }
        }
        LOGGER.info("H2 sample product options: created {} selectable values", created);
    }

    private ProductOption findOrCreateOption(Product product, Language language, Option definition, int position)
            throws ServiceException {
        MerchantStore store = product.getMerchantStore();
        String code = product.getSku() + "_" + definition.code;
        ProductOption option = options.getByCode(store, code);
        if (option == null) {
            option = new ProductOption();
            option.setMerchantStore(store);
            option.setCode(code);
            option.setProductOptionType(ProductOptionType.Select.name());
            option.setProductOptionSortOrder(position);

            ProductOptionDescription description = new ProductOptionDescription();
            description.setProductOption(option);
            description.setLanguage(language);
            description.setName(definition.name);
            option.getDescriptions().add(description);
            options.saveOrUpdate(option);
        }
        return option;
    }

    private ProductOptionValue findOrCreateValue(ProductOption option, Language language, String label, int position)
            throws ServiceException {
        MerchantStore store = option.getMerchantStore();
        String code = option.getCode() + "_" + (position + 1);
        ProductOptionValue value = values.getByCode(store, code);
        if (value == null) {
            value = new ProductOptionValue();
            value.setMerchantStore(store);
            value.setCode(code);
            value.setProductOptionValueSortOrder(position);

            ProductOptionValueDescription description = new ProductOptionValueDescription();
            description.setProductOptionValue(value);
            description.setLanguage(language);
            description.setName(label);
            value.getDescriptions().add(description);
            values.saveOrUpdate(value);
        }
        return value;
    }

    private static class Option {
        private final String code;
        private final String name;
        private final List<String> labels;

        private Option(String code, String name, String... labels) {
            this.code = code;
            this.name = name;
            this.labels = List.of(labels);
        }
    }
}
