package com.finova.banking.common.cache;

import com.finova.banking.customer.dto.CustomerResponse;

import java.time.Duration;
import java.util.Map;

import org.springframework.cache.CacheManager;
import org.springframework.cache.Cache;
import org.springframework.cache.support.NoOpCacheManager;
import org.springframework.cache.transaction.TransactionAwareCacheDecorator;
import org.springframework.beans.factory.annotation.Value;
import java.util.Collection;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

@Configuration
@EnableCaching
public class RedisCacheConfig implements CachingConfigurer {

    public static final String CUSTOMER_PROFILES = "customer-profiles";

    @Bean
    public CacheManager cacheManager(
            RedisConnectionFactory connectionFactory,
            @Value("${finova.cache.enabled:true}") boolean enabled) {
        if (!enabled) return new NoOpCacheManager();

        RedisCacheConfiguration defaults = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(5))
                .disableCachingNullValues()
                .prefixCacheNameWith("finova:cache:")
                .serializeKeysWith(
                        RedisSerializationContext.SerializationPair
                                .fromSerializer(
                                        new StringRedisSerializer()));

        RedisCacheConfiguration customerProfiles = defaults
                .entryTtl(Duration.ofSeconds(60))
                .serializeValuesWith(
                        RedisSerializationContext.SerializationPair
                                .fromSerializer(
                                        new JacksonJsonRedisSerializer<>(
                                                CustomerResponse.class)));

        RedisCacheManager delegate = RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(defaults)
                .withInitialCacheConfigurations(
                        Map.of(CUSTOMER_PROFILES, customerProfiles))
                .disableCreateOnMissingCache()
                .build();
        delegate.afterPropertiesSet();
        return new CacheManager() {
            @Override public Cache getCache(String name) {
                Cache cache = delegate.getCache(name);
                return cache == null ? null : new TransactionAwareCacheDecorator(
                        new FailureTolerantCache(cache, errorHandler()));
            }
            @Override public Collection<String> getCacheNames() {
                return delegate.getCacheNames();
            }
        };
    }

    @Override
    public CacheErrorHandler errorHandler() {
        return new RedisCacheErrorHandler();
    }
}
