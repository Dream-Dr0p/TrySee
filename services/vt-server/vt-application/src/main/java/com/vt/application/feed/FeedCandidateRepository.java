package com.vt.application.feed;

import com.vt.domain.feed.FeedCandidate;

import java.util.List;

/**
 * 四路召回查询端口。SQL 层只排除「不可见 / 自己 / 不感兴趣」，
 * 曝光与作者频控必须在排序阶段做，否则候选不足会导致页码漂移。
 */
public interface FeedCandidateRepository {

    List<FeedCandidate> recall(RecallQuery query);

    record RecallQuery(long viewerId, List<String> interestCodes, int interestLimit,
                       int newCreatorLimit, int hotLimit, int exploreLimit) {
    }
}
