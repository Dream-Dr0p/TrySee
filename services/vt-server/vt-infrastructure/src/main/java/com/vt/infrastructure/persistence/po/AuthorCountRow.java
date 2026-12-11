package com.vt.infrastructure.persistence.po;

/**
 * 作者当日曝光次数行。
 */
public class AuthorCountRow {

    private Long authorId;
    private Long total;

    public Long getAuthorId() {
        return authorId;
    }

    public void setAuthorId(Long authorId) {
        this.authorId = authorId;
    }

    public Long getTotal() {
        return total;
    }

    public void setTotal(Long total) {
        this.total = total;
    }
}
