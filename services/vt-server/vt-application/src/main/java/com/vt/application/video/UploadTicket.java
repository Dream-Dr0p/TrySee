package com.vt.application.video;

import java.time.Instant;
import java.util.Map;

/**
 * 上传凭证：url + fields 原样交给浏览器 FormData，file 字段必须最后追加。
 */
public record UploadTicket(String url, Map<String, String> fields, String objectKey, Instant expiresAt) {
}
