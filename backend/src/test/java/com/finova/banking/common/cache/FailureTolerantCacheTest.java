package com.finova.banking.common.cache;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.transaction.TransactionAwareCacheDecorator;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.*;
class FailureTolerantCacheTest {
    @Test void deferredMutationsDoNotThrowAfterCommit() {
        Cache raw=mock(Cache.class);
        when(raw.getName()).thenReturn("customer-profiles");
        doThrow(new IllegalStateException("offline")).when(raw).put("key","value");
        doThrow(new IllegalStateException("offline")).when(raw).evict("key");
        doThrow(new IllegalStateException("offline")).when(raw).clear();
        Cache cache=new TransactionAwareCacheDecorator(new FailureTolerantCache(raw,new RedisCacheErrorHandler()));
        TransactionSynchronizationManager.initSynchronization();
        try {
            cache.put("key","value"); cache.evict("key"); cache.clear();
            verify(raw,never()).evict("key");
            assertThatCode(() -> TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCommit())).doesNotThrowAnyException();
            verify(raw).put("key","value"); verify(raw).evict("key"); verify(raw).clear();
        } finally { TransactionSynchronizationManager.clearSynchronization(); }
    }
}
