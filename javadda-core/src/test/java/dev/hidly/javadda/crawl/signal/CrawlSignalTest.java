package dev.hidly.javadda.crawl.signal;

import dev.hidly.javadda.crawl.data.exception.CrawlRunningException;
import dev.hidly.javadda.infra.redis.RedisService;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class CrawlSignalTest {
    @Test
    void 요청을_남긴다() {
        var redis = mock(RedisService.class);
        when(redis.setIfAbsent(eq(CrawlSignal.REQUEST_KEY), eq("ALL"), any())).thenReturn(true);
        new CrawlSignal(redis).request(CrawlTarget.ALL);
        verify(redis).setIfAbsent(eq(CrawlSignal.REQUEST_KEY), eq("ALL"), eq(CrawlSignal.REQUEST_TTL));
    }

    @Test
    void 돌고_있으면_409다() {
        var redis = mock(RedisService.class);
        when(redis.hasKey(CrawlSignal.RUNNING_KEY)).thenReturn(true);
        assertThrows(CrawlRunningException.class, () -> new CrawlSignal(redis).request(CrawlTarget.ALL));
        verify(redis, never()).setIfAbsent(any(), any(), any());
    }

    @Test
    void 기다리는_요청이_있으면_409다() {
        var redis = mock(RedisService.class);
        when(redis.setIfAbsent(any(), any(), any())).thenReturn(false);
        assertThrows(CrawlRunningException.class, () -> new CrawlSignal(redis).request(CrawlTarget.POSTINGS));
    }

    @Test
    void 요청은_한_번만_읽히고_모르는_값은_버린다() {
        var redis = mock(RedisService.class);
        when(redis.getAndDelete(CrawlSignal.REQUEST_KEY)).thenReturn("BLOGS", "NOPE", null);
        var signal = new CrawlSignal(redis);
        assertEquals(Optional.of(CrawlTarget.BLOGS), signal.takeRequest());
        assertEquals(Optional.empty(), signal.takeRequest());
        assertEquals(Optional.empty(), signal.takeRequest());
    }
}
