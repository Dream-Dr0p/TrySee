package com.vt.infrastructure.storage;

import com.vt.application.port.ObjectStorage;
import com.vt.application.port.StorageException;
import io.minio.BucketExistsArgs;
import io.minio.DownloadObjectArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PostPolicy;
import io.minio.RemoveObjectArgs;
import io.minio.StatObjectArgs;
import io.minio.StatObjectResponse;
import io.minio.UploadObjectArgs;
import io.minio.http.Method;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * MinIO 适配：POST policy 直传、签名 GET、HEAD 复核、下载与回传。
 */
@Component
public class MinioObjectStorage implements ObjectStorage {

    private static final Logger log = LoggerFactory.getLogger(MinioObjectStorage.class);

    private final MinioClient client;
    private final String endpoint;
    private final String bucket;

    public MinioObjectStorage(MinioClient client,
                              @Value("${app.storage.endpoint}") String endpoint,
                              @Value("${app.storage.bucket}") String bucket) {
        this.client = client;
        this.endpoint = endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint;
        this.bucket = bucket;
    }

    /** 启动自检：桶不存在则尝试创建；连不上只告警，不阻塞本地开发。 */
    @PostConstruct
    void ensureBucket() {
        try {
            boolean exists = client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
            if (!exists) {
                client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
                log.info("已创建对象存储桶 {}", bucket);
            }
        } catch (Exception ex) {
            log.warn("对象存储自检失败（bucket={}）：{}", bucket, ex.getMessage());
        }
    }

    @Override
    public PresignedPost presignPost(String objectKey, long size, String contentType, Duration ttl) {
        try {
            PostPolicy policy = new PostPolicy(bucket, ZonedDateTime.now().plus(ttl));
            policy.addContentLengthRangeCondition(size, size);
            policy.addEqualsCondition("key", objectKey);
            policy.addEqualsCondition("Content-Type", contentType);
            Map<String, String> formData = new HashMap<>(client.getPresignedPostFormData(policy));
            formData.putIfAbsent("key", objectKey);
            formData.putIfAbsent("Content-Type", contentType);
            return new PresignedPost(endpoint + "/" + bucket, formData, Instant.now().plus(ttl));
        } catch (Exception ex) {
            throw new StorageException("生成上传凭证失败", ex);
        }
    }

    @Override
    public String presignGet(String objectKey, Duration ttl) {
        try {
            return client.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(Method.GET)
                    .bucket(bucket)
                    .object(objectKey)
                    .expiry((int) ttl.toSeconds())
                    .build());
        } catch (Exception ex) {
            throw new StorageException("生成播放地址失败", ex);
        }
    }

    @Override
    public ObjectStat stat(String objectKey) {
        try {
            StatObjectResponse stat = client.statObject(StatObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .build());
            return new ObjectStat(stat.size(), stat.contentType());
        } catch (Exception ex) {
            throw new StorageException("对象不存在：" + objectKey, ex);
        }
    }

    @Override
    public void download(String objectKey, Path target) {
        try {
            client.downloadObject(DownloadObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .filename(target.toString())
                    .overwrite(true)
                    .build());
        } catch (Exception ex) {
            throw new StorageException("下载对象失败：" + objectKey, ex);
        }
    }

    @Override
    public void upload(String objectKey, Path file, String contentType) {
        try {
            client.uploadObject(UploadObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .filename(file.toString())
                    .contentType(contentType)
                    .build());
        } catch (Exception ex) {
            throw new StorageException("上传对象失败：" + objectKey, ex);
        }
    }

    @Override
    public void remove(String objectKey) {
        try {
            client.removeObject(RemoveObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .build());
        } catch (Exception ex) {
            log.warn("删除对象失败（忽略）：{}", objectKey, ex);
        }
    }
}
