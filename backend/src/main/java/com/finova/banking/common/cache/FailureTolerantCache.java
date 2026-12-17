package com.finova.banking.common.cache;

import java.util.concurrent.Callable;
import org.springframework.cache.Cache;
import org.springframework.cache.interceptor.CacheErrorHandler;

/** Handles deferred mutation failures inside the after-commit callback. */
final class FailureTolerantCache implements Cache {
    private final Cache delegate;
    private final CacheErrorHandler errors;
    FailureTolerantCache(Cache delegate, CacheErrorHandler errors) {
        this.delegate = delegate;
        this.errors = errors;
    }
    @Override public String getName() { return delegate.getName(); }
    @Override public Object getNativeCache() { return delegate.getNativeCache(); }
    @Override public ValueWrapper get(Object key) { return delegate.get(key); }
    @Override public <T> T get(Object key, Class<T> type) { return delegate.get(key, type); }
    @Override public <T> T get(Object key, Callable<T> loader) { return delegate.get(key, loader); }
    @Override public void put(Object key, Object value) {
        try { delegate.put(key, value); }
        catch (RuntimeException ex) { errors.handleCachePutError(ex, this, key, value); }
    }
    @Override public void evict(Object key) {
        try { delegate.evict(key); }
        catch (RuntimeException ex) { errors.handleCacheEvictError(ex, this, key); }
    }
    @Override public void clear() {
        try { delegate.clear(); }
        catch (RuntimeException ex) { errors.handleCacheClearError(ex, this); }
    }
}
