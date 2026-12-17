package com.finova.banking.common.cache;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.interceptor.CacheErrorHandler;

@Slf4j
public class RedisCacheErrorHandler implements CacheErrorHandler {

    @Override
    public void handleCacheGetError(
            RuntimeException exception,
            Cache cache,
            Object key) {

        log.warn("Cache read failed. cache={}, error={}",
                cache.getName(),
                exception.getClass().getSimpleName());
    }

    @Override
    public void handleCachePutError(
            RuntimeException exception,
            Cache cache,
            Object key,
            Object value) {

        log.warn("Cache write failed. cache={}, error={}",
                cache.getName(),
                exception.getClass().getSimpleName());
    }

    @Override
    public void handleCacheEvictError(
            RuntimeException exception,
            Cache cache,
            Object key) {

        log.warn("Cache eviction failed. cache={}, error={}",
                cache.getName(),
                exception.getClass().getSimpleName());
    }

    @Override
    public void handleCacheClearError(
            RuntimeException exception,
            Cache cache) {

        log.warn("Cache clear failed. cache={}, error={}",
                cache.getName(),
                exception.getClass().getSimpleName());
    }
}
