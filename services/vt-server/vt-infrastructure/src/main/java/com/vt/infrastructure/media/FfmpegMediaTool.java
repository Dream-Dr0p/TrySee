package com.vt.infrastructure.media;

import com.vt.application.port.MediaTool;
import com.vt.application.port.MediaToolException;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 宿主机 ffmpeg/ffprobe 适配。
 *
 * <p>统一 ProcessBuilder(List) 传参，避免 Windows 路径含空格/中文时被 shell 拆开；
 * 加 -nostdin、-y，超时强制 kill。启动时探测二进制，缺失即 fail-fast，不静默跳过转码。</p>
 */
@Component
public class FfmpegMediaTool implements MediaTool {

    private static final Logger log = LoggerFactory.getLogger(FfmpegMediaTool.class);

    private static final long FFPROBE_TIMEOUT_SECONDS = 30;
    private static final long TRANSCODE_TIMEOUT_SECONDS = 600;
    private static final long COVER_TIMEOUT_SECONDS = 60;

    private final String ffmpegPath;
    private final String ffprobePath;

    public FfmpegMediaTool(@Value("${app.media.ffmpeg-path}") String ffmpegPath,
                           @Value("${app.media.ffprobe-path}") String ffprobePath) {
        this.ffmpegPath = ffmpegPath;
        this.ffprobePath = ffprobePath;
    }

    @PostConstruct
    void checkBinaries() {
        requireAvailable(ffmpegPath, "-version");
        requireAvailable(ffprobePath, "-version");
        log.info("ffmpeg 自检通过：{} / {}", ffmpegPath, ffprobePath);
    }

    @Override
    public MediaProbe probe(Path file) {
        List<String> command = List.of(ffprobePath,
                "-v", "error",
                "-show_entries", "format=duration,format_name:stream=codec_type",
                "-of", "default=noprint_wrappers=1",
                file.toString());
        String output = run(command, FFPROBE_TIMEOUT_SECONDS);

        long durationMs = 0;
        String container = null;
        boolean hasVideo = false;
        boolean hasAudio = false;
        for (String line : output.split("\\R")) {
            int index = line.indexOf('=');
            if (index <= 0) {
                continue;
            }
            String key = line.substring(0, index).trim();
            String value = line.substring(index + 1).trim();
            switch (key) {
                case "duration" -> durationMs = Math.round(Double.parseDouble(safeNumber(value)) * 1000);
                case "format_name" -> container = value.split(",")[0];
                case "codec_type" -> {
                    if ("video".equals(value)) {
                        hasVideo = true;
                    } else if ("audio".equals(value)) {
                        hasAudio = true;
                    }
                }
                default -> {
                }
            }
        }
        if (!hasVideo) {
            throw new MediaToolException("ffprobe 未读取到视频流");
        }
        return new MediaProbe(durationMs, container == null ? "unknown" : container, hasVideo, hasAudio);
    }

    @Override
    public void transcode(Path input, Path output) {
        List<String> command = new ArrayList<>(List.of(ffmpegPath,
                "-nostdin", "-y",
                "-i", input.toString(),
                "-vf", "scale=-2:720",
                "-c:v", "libx264",
                "-crf", "23",
                "-preset", "veryfast",
                "-c:a", "aac",
                "-b:a", "128k",
                "-movflags", "+faststart",
                output.toString()));
        run(command, TRANSCODE_TIMEOUT_SECONDS);
        if (!Files.exists(output) || sizeOf(output) <= 0) {
            throw new MediaToolException("ffmpeg 未产出转码文件");
        }
    }

    @Override
    public boolean extractCover(Path input, Path output) {
        // 时长短于 1s 的视频取不到帧，退到 0.1s 兜底；都失败则由调用方降级为无封面
        if (tryExtract(input, output, "1")) {
            return true;
        }
        return tryExtract(input, output, "0.1");
    }

    private boolean tryExtract(Path input, Path output, String seekSeconds) {
        List<String> command = List.of(ffmpegPath,
                "-nostdin", "-y",
                "-ss", seekSeconds,
                "-i", input.toString(),
                "-frames:v", "1",
                "-q:v", "2",
                output.toString());
        try {
            run(command, COVER_TIMEOUT_SECONDS);
            return Files.exists(output) && sizeOf(output) > 0;
        } catch (MediaToolException ex) {
            return false;
        }
    }

    private void requireAvailable(String binary, String flag) {
        try {
            run(List.of(binary, flag), 10);
        } catch (MediaToolException ex) {
            throw new IllegalStateException("媒体工具不可用：" + binary, ex);
        }
    }

    /** 执行外部进程，输出合并进临时文件；超时强制 kill 并抛出。 */
    private String run(List<String> command, long timeoutSeconds) {
        Path logFile = null;
        try {
            logFile = Files.createTempFile("vt-media-", ".log");
            ProcessBuilder builder = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .redirectOutput(logFile.toFile());
            Process process = builder.start();
            boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new MediaToolException("媒体命令超时：" + command.get(0));
            }
            String output = Files.readString(logFile, StandardCharsets.UTF_8);
            if (process.exitValue() != 0) {
                throw new MediaToolException("媒体命令失败（exit=" + process.exitValue() + "）："
                        + truncate(output));
            }
            return output;
        } catch (IOException ex) {
            throw new MediaToolException("媒体命令执行异常：" + ex.getMessage(), ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new MediaToolException("媒体命令被中断", ex);
        } finally {
            if (logFile != null) {
                try {
                    Files.deleteIfExists(logFile);
                } catch (IOException ignored) {
                    // 临时日志清理失败不影响结果
                }
            }
        }
    }

    private static long sizeOf(Path path) {
        try {
            return Files.size(path);
        } catch (IOException ex) {
            return 0;
        }
    }

    private static String safeNumber(String value) {
        return value == null || value.isBlank() || "N/A".equals(value) ? "0" : value;
    }

    private static String truncate(String text) {
        if (text == null) {
            return "";
        }
        return text.length() <= 2000 ? text : text.substring(text.length() - 2000);
    }
}
