package com.vt.web.common;

/**
 * 游标分页结果。与契约里的 CursorPage 结构一致。
 */
public record CursorPage<T>(java.util.List<T> items, String nextCursor, boolean hasMore) {

    public static <T> CursorPage<T> of(java.util.List<T> items, String nextCursor) {
        return new CursorPage<>(items, nextCursor, nextCursor != null);
    }
}
