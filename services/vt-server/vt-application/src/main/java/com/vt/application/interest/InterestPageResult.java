package com.vt.application.interest;

import com.vt.domain.interest.InterestTag;

import java.util.List;

/**
 * 管理端游标分页结果。nextSort / nextId 为空表示没有下一页。
 */
public record InterestPageResult(List<InterestTag> items, boolean hasMore, Integer nextSort, Long nextId) {
}
