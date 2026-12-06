package com.salesmanager.test.reference;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.cache.annotation.AnnotationCacheOperationSource;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.cache.interceptor.CacheInterceptor;

import com.salesmanager.core.business.repositories.reference.language.LanguageRepository;
import com.salesmanager.core.business.services.reference.language.LanguageService;
import com.salesmanager.core.business.services.reference.language.LanguageServiceImpl;
import com.salesmanager.core.model.reference.language.Language;

public class LanguageCacheTest {

    @Test
    public void languageCreatedAfterLookupIsFoundAndThenCached() throws Exception {
        LanguageRepository repository = mock(LanguageRepository.class);
        Language korean = new Language("ko");
        when(repository.findByCode("ko")).thenReturn(null, korean);

        CacheInterceptor interceptor = new CacheInterceptor();
        interceptor.setCacheManager(new ConcurrentMapCacheManager("languageByCode"));
        interceptor.setCacheOperationSources(new AnnotationCacheOperationSource());
        interceptor.afterPropertiesSet();
        interceptor.afterSingletonsInstantiated();

        ProxyFactory factory = new ProxyFactory(new LanguageServiceImpl(repository));
        factory.addAdvice(interceptor);
        LanguageService service = (LanguageService) factory.getProxy();

        assertNull(service.getByCode("ko"));
        assertSame(korean, service.getByCode("ko"));
        assertSame(korean, service.getByCode("ko"));
        verify(repository, times(2)).findByCode("ko");
    }
}
