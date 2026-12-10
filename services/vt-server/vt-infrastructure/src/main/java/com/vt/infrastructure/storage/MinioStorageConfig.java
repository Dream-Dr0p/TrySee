package com.vt.infrastructure.storage;

import io.minio.MinioClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MinIO 客户端装配。endpoint 同时用于拼 POST policy 的上传地址。
 */
@Configuration
public class MinioStorageConfig {

    @Bean
    public MinioClient minioClient(@Value("${app.storage.endpoint}") String endpoint,
                                   @Value("${app.storage.access-key}") String accessKey,
                                   @Value("${app.storage.secret-key}") String secretKey) {
        return MinioClient.builder()
                .endpoint(endpoint)
                .credentials(accessKey, secretKey)
                .build();
    }
}
