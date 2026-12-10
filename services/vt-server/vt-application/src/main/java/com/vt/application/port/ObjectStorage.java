package com.vt.application.port;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * 对象存储端口。key 一律由应用层生成，前端不得提交或改写。
 */
public interface ObjectStorage {

    /** 生成 POST policy 表单；大小与 Content-Type 限制前移到对象存储。 */
    PresignedPost presignPost(String objectKey, long size, String contentType, Duration ttl);

    /** 生成短时 GET 地址，播放 120 秒、封面 10 分钟。 */
    String presignGet(String objectKey, Duration ttl);

    /** HEAD 复核对象存在性、大小与类型。对象不存在时抛 {@link StorageException}。 */
    ObjectStat stat(String objectKey);

    void download(String objectKey, Path target);

    void upload(String objectKey, Path file, String contentType);

    void remove(String objectKey);

    record PresignedPost(String url, Map<String, String> fields, Instant expiresAt) {
    }

    record ObjectStat(long size, String contentType) {
    }
}
