package com.vt.infrastructure.persistence.po;

/**
 * 批量统计的通用行：videoId + 计数。
 */
public class IdCountRow {

    private Long videoId;
    private Long total;

    public Long getVideoId() {
        return videoId;
    }

    public void setVideoId(Long videoId) {
        this.videoId = videoId;
    }

    public Long getTotal() {
        return total;
    }

    public void setTotal(Long total) {
        this.total = total;
    }
}
