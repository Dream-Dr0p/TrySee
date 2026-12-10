package com.vt.application.video;

import com.vt.application.port.MediaTool;
import com.vt.application.port.MediaToolException;
import com.vt.application.port.ObjectStorage;
import com.vt.domain.video.TranscodeTask;
import com.vt.domain.video.TranscodeTaskRepository;
import com.vt.domain.video.Video;
import com.vt.domain.video.VideoRepository;
import com.vt.domain.video.VideoStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * 转码执行：抢占任务 → 下载原片 → ffprobe → ffmpeg → 回传产物 → 改状态。
 *
 * <p>单实例部署，owner 固定；启动时把遗留 RUNNING 重置为 PENDING 做崩溃恢复。</p>
 */
@Service
public class TranscodeWorkerService {

    private static final Logger log = LoggerFactory.getLogger(TranscodeWorkerService.class);
    private static final String WORKER_OWNER = "vt-worker-1";
    private static final Duration STALE_TEMP_AGE = Duration.ofHours(24);

    private final TranscodeTaskRepository transcodeTaskRepository;
    private final VideoRepository videoRepository;
    private final ObjectStorage objectStorage;
    private final MediaTool mediaTool;
    private final Duration maxDuration;
    private final Path tempDir;

    public TranscodeWorkerService(TranscodeTaskRepository transcodeTaskRepository,
                                  VideoRepository videoRepository,
                                  ObjectStorage objectStorage,
                                  MediaTool mediaTool,
                                  @Value("${app.video.max-duration}") Duration maxDuration,
                                  @Value("${app.media.temp-dir}") String tempDir) {
        this.transcodeTaskRepository = transcodeTaskRepository;
        this.videoRepository = videoRepository;
        this.objectStorage = objectStorage;
        this.mediaTool = mediaTool;
        this.maxDuration = maxDuration;
        this.tempDir = Path.of(tempDir);
    }

    /** 启动恢复：重置本实例遗留的 RUNNING 任务，清理超 24h 的临时文件。 */
    public void recover() {
        int reset = transcodeTaskRepository.resetRunningOwnedBy(WORKER_OWNER);
        if (reset > 0) {
            log.warn("启动恢复：{} 个 RUNNING 转码任务已重置为 PENDING", reset);
        }
        cleanStaleTemp();
    }

    /** 抢占并执行一条任务；没有可执行任务返回 false。 */
    public boolean processNext() {
        Optional<TranscodeTask> claimed = transcodeTaskRepository.claimNext(WORKER_OWNER, Instant.now());
        if (claimed.isEmpty()) {
            return false;
        }
        execute(claimed.get());
        return true;
    }

    private void execute(TranscodeTask task) {
        Path workDir = null;
        try {
            Video video = videoRepository.findById(task.videoId())
                    .orElseThrow(() -> new MediaToolException("视频不存在"));
            if (video.deleted()) {
                throw new MediaToolException("视频已删除");
            }
            if (video.status() == VideoStatus.TRANSCODE_FAILED) {
                video.retryTranscoding();
            }
            if (video.status() != VideoStatus.TRANSCODING) {
                throw new MediaToolException("视频状态不是 TRANSCODING：" + video.status());
            }

            workDir = Files.createDirectories(tempDir.resolve("task-" + task.id()));
            Path original = workDir.resolve("original." + extensionOf(video.originalKey()));
            Path play = workDir.resolve("play.mp4");
            Path cover = workDir.resolve("cover.jpg");

            objectStorage.download(video.originalKey(), original);
            MediaTool.MediaProbe probe = mediaTool.probe(original);
            if (!probe.hasVideo()) {
                throw new MediaToolException("文件缺少视频流");
            }
            if (probe.durationMs() > maxDuration.toMillis()) {
                throw new MediaToolException("视频时长超过 " + maxDuration.toMinutes() + " 分钟");
            }

            mediaTool.transcode(original, play);
            String parentKey = parentKey(video.originalKey());
            String playKey = parentKey + "play.mp4";
            objectStorage.upload(playKey, play, "video/mp4");

            String coverKey = video.coverKey();
            if (coverKey == null) {
                if (mediaTool.extractCover(original, cover)) {
                    coverKey = parentKey + "cover.jpg";
                    objectStorage.upload(coverKey, cover, "image/jpeg");
                } else {
                    log.warn("抽帧失败，视频 {} 暂不生成封面", video.publicId());
                }
            }

            video.markTranscoded(playKey, coverKey, probe.durationMs());
            videoRepository.update(video);

            task.succeed();
            transcodeTaskRepository.update(task);
            log.info("转码完成 video={} playKey={} durationMs={}", video.publicId(), playKey, probe.durationMs());
        } catch (Exception ex) {
            String message = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
            log.warn("转码失败 task={} video={}：{}", task.id(), task.videoId(), message);
            boolean retryable = task.markFailed(message, Instant.now());
            transcodeTaskRepository.update(task);
            videoRepository.findById(task.videoId()).ifPresent(video -> {
                if (video.status() == VideoStatus.TRANSCODING) {
                    video.markTranscodeFailed(!retryable);
                    videoRepository.update(video);
                }
            });
        } finally {
            deleteQuietly(workDir);
        }
    }

    private void cleanStaleTemp() {
        if (!Files.isDirectory(tempDir)) {
            return;
        }
        Instant threshold = Instant.now().minus(STALE_TEMP_AGE);
        try (Stream<Path> children = Files.list(tempDir)) {
            children.filter(Files::isDirectory).forEach(child -> {
                try {
                    FileTime lastModified = Files.getLastModifiedTime(child);
                    if (lastModified.toInstant().isBefore(threshold)) {
                        deleteQuietly(child);
                    }
                } catch (IOException ex) {
                    log.debug("清理临时目录失败：{}", child, ex);
                }
            });
        } catch (IOException ex) {
            log.debug("扫描临时目录失败：{}", tempDir, ex);
        }
    }

    private static void deleteQuietly(Path dir) {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(dir)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // 临时文件清理失败不影响主流程
                }
            });
        } catch (IOException ignored) {
            // 同上
        }
    }

    private static String extensionOf(String key) {
        int index = key.lastIndexOf('.');
        return index < 0 ? "bin" : key.substring(index + 1);
    }

    private static String parentKey(String key) {
        return key.substring(0, key.lastIndexOf('/') + 1);
    }
}
