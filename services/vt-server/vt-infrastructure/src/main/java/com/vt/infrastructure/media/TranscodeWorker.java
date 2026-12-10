package com.vt.infrastructure.media;

import com.vt.application.video.TranscodeWorkerService;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 转码 Worker：每 2 秒轮询，最多 2 个并发执行；启动时做崩溃恢复。
 */
@Component
public class TranscodeWorker {

    private static final Logger log = LoggerFactory.getLogger(TranscodeWorker.class);
    private static final int CONCURRENCY = 2;

    private final TranscodeWorkerService workerService;
    private final ThreadPoolTaskExecutor executor;
    private final AtomicInteger running = new AtomicInteger();

    public TranscodeWorker(TranscodeWorkerService workerService) {
        this.workerService = workerService;
        ThreadPoolTaskExecutor pool = new ThreadPoolTaskExecutor();
        pool.setCorePoolSize(CONCURRENCY);
        pool.setMaxPoolSize(CONCURRENCY);
        pool.setQueueCapacity(20);
        pool.setThreadNamePrefix("vt-transcode-");
        pool.initialize();
        this.executor = pool;
    }

    @PostConstruct
    void recoverOnStartup() {
        workerService.recover();
    }

    @Scheduled(fixedDelay = 2000)
    public void poll() {
        if (running.incrementAndGet() > CONCURRENCY) {
            running.decrementAndGet();
            return;
        }
        executor.execute(() -> {
            try {
                workerService.processNext();
            } catch (Exception ex) {
                log.error("转码 Worker 异常", ex);
            } finally {
                running.decrementAndGet();
            }
        });
    }
}
