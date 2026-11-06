package dev.hidly.javadda.crawl.service;

import dev.hidly.javadda.crawl.signal.CrawlSignal;
import dev.hidly.javadda.crawl.signal.CrawlTarget;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CrawlServiceTest {
    private CrawlService serviceWith(CrawlSignal signal, ThreadPoolTaskExecutor executor) {
        return new CrawlService(null, null, null, null, null, null, null, null, null, null, null, signal, executor);
    }

    @Test
    void 한_번에_하나만_돌린다() {
        var executor = mock(ThreadPoolTaskExecutor.class);
        var service = serviceWith(mock(CrawlSignal.class), executor);
        assertTrue(service.runAsync(CrawlTarget.ALL));
        assertTrue(service.isRunning());
        assertFalse(service.runAsync(CrawlTarget.ALL));
        verify(executor, times(1)).execute(any(Runnable.class));
    }

    @Test
    void 실행기가_받지_않으면_자리를_풀어_준다() {
        var executor = mock(ThreadPoolTaskExecutor.class);
        doThrow(new IllegalStateException("executor unavailable")).when(executor).execute(any(Runnable.class));
        var service = serviceWith(mock(CrawlSignal.class), executor);
        assertThrows(IllegalStateException.class, () -> service.runAsync(CrawlTarget.ALL));
        assertFalse(service.isRunning());
    }

    @Test
    void 관리자가_남긴_요청을_읽어_돌린다() {
        var executor = mock(ThreadPoolTaskExecutor.class);
        var signal = mock(CrawlSignal.class);
        when(signal.takeRequest()).thenReturn(Optional.of(CrawlTarget.BLOGS));
        var service = serviceWith(signal, executor);
        service.pollRequest();
        assertTrue(service.isRunning());
        verify(executor).execute(any(Runnable.class));
    }

    @Test
    void 도는_동안에는_요청을_읽지_않는다() {
        var executor = mock(ThreadPoolTaskExecutor.class);
        var signal = mock(CrawlSignal.class);
        var service = serviceWith(signal, executor);
        service.runAsync(CrawlTarget.ALL);
        service.pollRequest();
        verify(signal, never()).takeRequest();
    }

    @Test
    void 다른_배치가_잠금을_잡고_있으면_건너뛰고_자리를_푼다() {
        var signal = mock(CrawlSignal.class);
        when(signal.acquire(anyString())).thenReturn(false);
        var service = serviceWith(signal, mock(ThreadPoolTaskExecutor.class));
        service.runClaimed(CrawlTarget.ALL);
        assertFalse(service.isRunning());
        verify(signal, never()).release();
    }
}
