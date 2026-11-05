package dev.hidly.javadda.admin;

import dev.hidly.javadda.crawl.service.CrawlService;
import dev.hidly.javadda.crawl.data.exception.CrawlRunningException;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CrawlAdminTest {
    @Test void acceptedRequestReservesRunBeforeWorkerStarts() {
        var executor = mock(ThreadPoolTaskExecutor.class);
        var service = new CrawlService(null, null, null, null, null, null, null, null, null, null, null, executor);
        service.start(CrawlService.Target.ALL);
        assertTrue(service.isRunning());
        assertThrows(CrawlRunningException.class, () -> service.start(CrawlService.Target.ALL));
        verify(executor, times(1)).execute(any(Runnable.class));
    }
    @Test void rejectedTaskReleasesReservation() {
        var executor = mock(ThreadPoolTaskExecutor.class);
        doThrow(new IllegalStateException("executor unavailable")).when(executor).execute(any(Runnable.class));
        var service = new CrawlService(null, null, null, null, null, null, null, null, null, null, null, executor);
        assertThrows(IllegalStateException.class, () -> service.start(CrawlService.Target.ALL));
        assertFalse(service.isRunning());
    }
}
