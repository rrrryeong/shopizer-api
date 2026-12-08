package com.salesmanager.shop.init.data;

import java.math.BigDecimal;
import java.sql.Connection;
import java.util.Date;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.DependsOn;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.catalog.category.CategoryService;
import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.business.services.catalog.product.image.ProductImageService;
import com.salesmanager.core.business.services.catalog.product.type.ProductTypeService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.reference.currency.CurrencyService;
import com.salesmanager.core.business.services.reference.language.LanguageService;
import com.salesmanager.core.model.catalog.category.Category;
import com.salesmanager.core.model.catalog.category.CategoryDescription;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.availability.ProductAvailability;
import com.salesmanager.core.model.catalog.product.description.ProductDescription;
import com.salesmanager.core.model.catalog.product.image.ProductImage;
import com.salesmanager.core.model.catalog.product.price.ProductPrice;
import com.salesmanager.core.model.catalog.product.price.ProductPriceDescription;
import com.salesmanager.core.model.catalog.product.type.ProductType;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.currency.Currency;
import com.salesmanager.core.model.reference.language.Language;

/** Seeds the default H2 store after the reference data has been initialized. */
@Component
@org.springframework.core.annotation.Order(0)
@DependsOn("initializationLoader")
@ConditionalOnProperty(name = {"db.init.data", "db.init.sample-products"},
        havingValue = "true", matchIfMissing = true)
public class H2SampleProductLoader implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(H2SampleProductLoader.class);
    private static final String CATEGORY_CODE = "sample_products";
    private static final String SOLD_OUT_SKU = "SAMPLE_011";
    private static final String[][] SAMPLES = {
        {"SAMPLE_001", "리넨 테이블 조명", "linen-table-lamp", "59000", "은은한 빛과 리넨 갓으로 공간에 따뜻함을 더하는 테이블 조명입니다."},
        {"SAMPLE_002", "세라믹 화병", "ceramic-vase", "29000", "부드러운 곡선과 아이보리 색감이 돋보이는 세라믹 화병입니다."},
        {"SAMPLE_003", "내추럴 직조 러그", "woven-area-rug", "129000", "내추럴 베이지 색상으로 거실과 침실에 포근함을 더하는 러그입니다."},
        {"SAMPLE_004", "데코 쿠션", "decorative-cushion", "24000", "소파와 침대에 편안한 분위기를 더하는 베이지 쿠션입니다."},
        {"SAMPLE_005", "원형 벽 거울", "round-wall-mirror", "79000", "오크 프레임으로 현관과 거실에 자연스러운 포인트를 주는 벽 거울입니다."},
        {"SAMPLE_006", "오크 벽 선반", "oak-wall-shelf", "49000", "작은 소품과 책을 깔끔하게 전시할 수 있는 오크 벽 선반입니다."},
        {"SAMPLE_007", "리넨 커튼 세트", "linen-curtain-set", "69000", "자연광을 부드럽게 걸러 공간을 아늑하게 만드는 리넨 커튼 세트입니다."},
        {"SAMPLE_008", "보태니컬 액자", "framed-botanical-print", "39000", "식물 일러스트와 오크 프레임으로 벽을 꾸미는 인테리어 액자입니다."},
        {"SAMPLE_009", "소이 향초", "scented-soy-candle", "19000", "아이보리 용기에 담긴 소이 왁스 향초로 편안한 분위기를 연출합니다."},
        {"SAMPLE_010", "라탄 수납 바구니", "rattan-storage-basket", "34000", "담요와 생활 소품을 정리하는 데 좋은 내추럴 라탄 바구니입니다."},
        {SOLD_OUT_SKU, "라탄 수납 바구니 2개 세트", "rattan-storage-basket-set", "59000", "라탄 바구니 두 개로 담요와 생활 소품을 정리할 수 있는 세트입니다."}
    };

    private final DataSource dataSource;
    private final MerchantStoreService merchantStoreService;
    private final ProductService productService;
    private final ProductTypeService productTypeService;
    private final CategoryService categoryService;
    private final LanguageService languageService;
    private final CurrencyService currencyService;
    private final ProductImageService productImageService;

    public H2SampleProductLoader(DataSource dataSource, MerchantStoreService merchantStoreService,
            ProductService productService, ProductTypeService productTypeService,
            CategoryService categoryService, LanguageService languageService,
            CurrencyService currencyService, ProductImageService productImageService) {
        this.dataSource = dataSource;
        this.merchantStoreService = merchantStoreService;
        this.productService = productService;
        this.productTypeService = productTypeService;
        this.categoryService = categoryService;
        this.languageService = languageService;
        this.currencyService = currencyService;
        this.productImageService = productImageService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void run(ApplicationArguments args) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            if (!"H2".equalsIgnoreCase(connection.getMetaData().getDatabaseProductName())) {
                return;
            }
        }

        MerchantStore store = merchantStoreService.getByCode(MerchantStore.DEFAULT_STORE);
        if (store == null || store.getDefaultLanguage() == null) {
            throw new IllegalStateException("The default store must be initialized before seeding H2 products");
        }

        Language language = configureKoreanStore(store);
        ProductType type = productTypeService.getProductType(ProductType.GENERAL_TYPE);
        Category category = null;
        int created = 0;
        for (String[] sample : SAMPLES) {
            String sku = sample[0];
            if (productService.exists(sku, store)) {
                if (SOLD_OUT_SKU.equals(sku)) {
                    addSampleImageIfMissing(productService.getBySku(sku, store));
                }
                continue;
            }
            if (category == null) {
                category = getSampleCategory(store, language);
            }
            Product product = productService.saveProduct(createProduct(sample, store, language, type, category));
            addSampleImageIfMissing(product);
            created++;
        }
        LOGGER.info("H2 sample products: created {}, skipped {} existing SKUs", created, SAMPLES.length - created);
    }

    private void addSampleImageIfMissing(Product product) throws ServiceException {
        String imageName = product.getSku() + ".png";
        if (!product.getImages().isEmpty() || !new ClassPathResource("static/sample-products/" + imageName).exists()) {
            return;
        }
        ProductImage image = new ProductImage();
        image.setProduct(product);
        image.setProductImage(imageName);
        image.setDefaultImage(true);
        productImageService.saveOrUpdate(image);
    }

    private Language configureKoreanStore(MerchantStore store) throws ServiceException {
        Language language = languageService.getByCode("ko");
        if (language == null) {
            language = new Language("ko");
            languageService.create(language);
        }
        Currency currency = currencyService.getByCode("KRW");
        if (currency == null) {
            currency = new Currency();
            currency.setCurrency(java.util.Currency.getInstance("KRW"));
            currency.setName("대한민국 원");
            currencyService.create(currency);
        }
        store.setDefaultLanguage(language);
        store.setCurrency(currency);
        store.setCurrencyFormatNational(true);
        if (store.getLanguages().stream().noneMatch(item -> "ko".equals(item.getCode()))) {
            store.getLanguages().add(language);
        }
        merchantStoreService.update(store);
        return language;
    }

    private Category getSampleCategory(MerchantStore store, Language language) throws ServiceException {
        Category category = categoryService.getByCode(store, CATEGORY_CODE);
        if (category == null) {
            category = new Category();
            category.setCode(CATEGORY_CODE);
            category.setMerchantStore(store);
            category.setVisible(true);

            CategoryDescription description = new CategoryDescription();
            description.setCategory(category);
            description.setLanguage(language);
            description.setName("인테리어 소품");
            description.setSeUrl("home-decor");
            category.getDescriptions().add(description);
            categoryService.create(category);
        }
        return category;
    }

    private Product createProduct(String[] sample, MerchantStore store, Language language,
            ProductType type, Category category) {
        Product product = new Product();
        product.setSku(sample[0]);
        product.setMerchantStore(store);
        product.setType(type);
        product.setAvailable(true);
        product.setSortOrder(Integer.parseInt(sample[0].substring("SAMPLE_".length())));
        product.getCategories().add(category);

        ProductDescription description = new ProductDescription();
        description.setProduct(product);
        description.setLanguage(language);
        description.setName(sample[1]);
        description.setDescription(sample[4]);
        description.setSeUrl("sample-" + sample[2]);
        description.setMetatagTitle(sample[1]);
        product.getDescriptions().add(description);

        ProductAvailability availability = new ProductAvailability(product, store);
        availability.setSku(sample[0]);
        availability.setAvailable(true);
        availability.setProductDateAvailable(new Date());
        availability.setProductQuantity(SOLD_OUT_SKU.equals(product.getSku()) ? 0 : 100);
        availability.setProductQuantityOrderMin(1);
        product.getAvailabilities().add(availability);

        ProductPrice price = new ProductPrice();
        price.setDefaultPrice(true);
        price.setProductPriceAmount(new BigDecimal(sample[3]));
        price.setProductAvailability(availability);
        availability.getPrices().add(price);

        ProductPriceDescription priceDescription = new ProductPriceDescription();
        priceDescription.setProductPrice(price);
        priceDescription.setLanguage(language);
        priceDescription.setName("기본 가격");
        price.getDescriptions().add(priceDescription);
        return product;
    }
}
