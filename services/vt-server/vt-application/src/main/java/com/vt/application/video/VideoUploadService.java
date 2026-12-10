package com.vt.application.video;

import com.github.f4b6a3.ulid.UlidCreator;
import com.vt.application.port.ObjectStorage;
import com.vt.application.port.StorageException;
import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;
import com.vt.domain.interest.InterestTag;
import com.vt.domain.interest.InterestTagRepository;
import com.vt.domain.video.TranscodeTask;
import com.vt.domain.video.TranscodeTaskRepository;
import com.vt.domain.video.Video;
import com.vt.domain.video.VideoRepository;
import com.vt.domain.video.VideoStatus;
import com.vt.domain.video.VideoVisibility;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 上传链路：创建 → 申请凭证（POST policy）→ complete（HEAD 复核）→ 建转码任务。
 */
@Service
public class VideoUploadService {

    private static final int MAX_TAG_COUNT = 5;
    private static final long MAX_COVER_SIZE = 5L * 1024 * 1024;

    private static final Map<String, String> VIDEO_TYPES = Map.of(
            "video/mp4", "mp4",
            "video/quicktime", "mov",
            "video/webm", "webm");
    private static final Map<String, String> COVER_TYPES = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png");

    private final VideoRepository videoRepository;
    private final InterestTagRepository interestTagRepository;
    private final TranscodeTaskRepository transcodeTaskRepository;
    private final ObjectStorage objectStorage;
    private final long maxSizeBytes;
    private final Duration uploadUrlTtl;
    private final Duration coverUrlTtl;

    public VideoUploadService(VideoRepository videoRepository,
                              InterestTagRepository interestTagRepository,
                              TranscodeTaskRepository transcodeTaskRepository,
                              ObjectStorage objectStorage,
                              @Value("${app.video.max-size-bytes}") long maxSizeBytes,
                              @Value("${app.video.upload-url-ttl}") Duration uploadUrlTtl,
                              @Value("${app.video.cover-url-ttl}") Duration coverUrlTtl) {
        this.videoRepository = videoRepository;
        this.interestTagRepository = interestTagRepository;
        this.transcodeTaskRepository = transcodeTaskRepository;
        this.objectStorage = objectStorage;
        this.maxSizeBytes = maxSizeBytes;
        this.uploadUrlTtl = uploadUrlTtl;
        this.coverUrlTtl = coverUrlTtl;
    }

    @Transactional
    public VideoSummaryView create(long userId, String title, String description, String visibility,
                                   List<String> tagPublicIds) {
        List<String> tagIds = tagPublicIds == null ? List.of() : tagPublicIds.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(id -> !id.isEmpty())
                .distinct()
                .toList();
        if (tagIds.isEmpty() || tagIds.size() > MAX_TAG_COUNT) {
            throw new DomainException(DomainError.VIDEO_TAG_INVALID, "视频标签需选择 1–5 个");
        }
        List<InterestTag> tags = interestTagRepository.findByPublicIds(tagIds);
        if (tags.size() != tagIds.size() || tags.stream().anyMatch(tag -> !tag.enabled())) {
            throw new DomainException(DomainError.VIDEO_TAG_INVALID, "存在不可用的视频标签");
        }

        String publicId = UlidCreator.getUlid().toString();
        String baseKey = "video/" + YearMonth.now(ZoneOffset.UTC) + "/" + publicId;
        Video video = Video.create(publicId, userId, title, description,
                parseVisibility(visibility), baseKey + "/original");
        Video saved = videoRepository.create(video);
        videoRepository.replaceTags(saved.id(), tags.stream().map(InterestTag::id).toList());
        return VideoSummaryView.of(saved, objectStorage, coverUrlTtl);
    }

    /** 申请上传凭证；VIDEO 与 COVER 共用，key 与大小限制由服务端生成。 */
    @Transactional
    public UploadTicket createUploadUrl(long userId, String publicId, String kind, long size,
                                        String contentType) {
        Video video = requireOwned(userId, publicId);
        if (video.status() != VideoStatus.UPLOADING) {
            throw new DomainException(DomainError.VIDEO_STATE_INVALID, "当前状态不允许上传");
        }
        if (size <= 0) {
            throw new DomainException(DomainError.VIDEO_UPLOAD_INVALID, "文件大小不合法");
        }
        String parentKey = video.originalKey().substring(0, video.originalKey().lastIndexOf('/') + 1);

        if ("COVER".equalsIgnoreCase(kind)) {
            String ext = COVER_TYPES.get(contentType);
            if (ext == null) {
                throw new DomainException(DomainError.VIDEO_UPLOAD_INVALID, "封面仅支持 JPEG/PNG");
            }
            if (size > MAX_COVER_SIZE) {
                throw new DomainException(DomainError.VIDEO_UPLOAD_INVALID, "封面不能超过 5MB");
            }
            String coverKey = parentKey + "cover." + ext;
            video.assignCoverKey(coverKey);
            videoRepository.update(video);
            return ticket(coverKey, size, contentType);
        }

        String ext = VIDEO_TYPES.get(contentType);
        if (ext == null) {
            throw new DomainException(DomainError.VIDEO_UPLOAD_INVALID, "视频仅支持 MP4/MOV/WebM");
        }
        if (size > maxSizeBytes) {
            throw new DomainException(DomainError.VIDEO_UPLOAD_INVALID, "视频不能超过 500MB");
        }
        String originalKey = parentKey + "original." + ext;
        video.assignOriginalKey(originalKey);
        videoRepository.update(video);
        return ticket(originalKey, size, contentType);
    }

    /** 上传完成：HEAD 复核大小与类型，再置 TRANSCODING 并建任务。 */
    @Transactional
    public VideoSummaryView complete(long userId, String publicId) {
        Video video = requireOwned(userId, publicId);
        if (video.status() != VideoStatus.UPLOADING) {
            throw new DomainException(DomainError.VIDEO_STATE_INVALID, "当前状态不允许完成上传");
        }
        ObjectStorage.ObjectStat stat;
        try {
            stat = objectStorage.stat(video.originalKey());
        } catch (StorageException ex) {
            throw new DomainException(DomainError.VIDEO_UPLOAD_INVALID, "上传对象不存在或不可读");
        }
        if (stat.size() <= 0 || stat.size() > maxSizeBytes) {
            throw new DomainException(DomainError.VIDEO_UPLOAD_INVALID, "上传对象大小不合法");
        }
        if (!VIDEO_TYPES.containsKey(stat.contentType()) && !isVideoExtension(video.originalKey())) {
            throw new DomainException(DomainError.VIDEO_UPLOAD_INVALID, "上传对象类型不合法");
        }

        video.markUploaded(stat.size());
        videoRepository.update(video);
        transcodeTaskRepository.create(TranscodeTask.create(video.id()));
        return VideoSummaryView.of(video, objectStorage, coverUrlTtl);
    }

    private UploadTicket ticket(String objectKey, long size, String contentType) {
        ObjectStorage.PresignedPost post = objectStorage.presignPost(objectKey, size, contentType, uploadUrlTtl);
        return new UploadTicket(post.url(), post.fields(), objectKey, post.expiresAt());
    }

    private Video requireOwned(long userId, String publicId) {
        return videoRepository.findByPublicIdAndUserId(publicId, userId)
                .filter(video -> !video.deleted())
                .orElseThrow(() -> new DomainException(DomainError.NOT_FOUND));
    }

    private static boolean isVideoExtension(String key) {
        return VIDEO_TYPES.containsValue(key.substring(key.lastIndexOf('.') + 1).toLowerCase());
    }

    private static VideoVisibility parseVisibility(String visibility) {
        try {
            return VideoVisibility.valueOf(visibility);
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new DomainException(DomainError.PARAM_INVALID, "可见性只能是 PUBLIC 或 PRIVATE");
        }
    }
}
