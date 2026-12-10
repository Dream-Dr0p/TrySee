package com.vt.infrastructure.persistence;

import com.vt.domain.video.VideoReview;
import com.vt.domain.video.VideoReviewRepository;
import com.vt.domain.video.VideoStatus;
import com.vt.infrastructure.persistence.mapper.VideoReviewMapper;
import com.vt.infrastructure.persistence.po.VideoReviewPO;
import org.springframework.stereotype.Repository;

import java.time.ZoneOffset;

@Repository
public class VideoReviewRepositoryImpl implements VideoReviewRepository {

    private final VideoReviewMapper mapper;

    public VideoReviewRepositoryImpl(VideoReviewMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public VideoReview create(VideoReview review) {
        VideoReviewPO po = new VideoReviewPO();
        po.setVideoId(review.videoId());
        po.setReviewerAdminId(review.reviewerAdminId());
        po.setAction(review.action().name());
        po.setReasonCode(review.reasonCode());
        po.setReasonText(review.reasonText());
        po.setBeforeStatus(review.beforeStatus().name());
        po.setAfterStatus(review.afterStatus().name());
        mapper.insert(po);
        return VideoReview.restore(po.getId(), po.getVideoId(), po.getReviewerAdminId(),
                VideoReview.Action.valueOf(po.getAction()), po.getReasonCode(), po.getReasonText(),
                VideoStatus.valueOf(po.getBeforeStatus()), VideoStatus.valueOf(po.getAfterStatus()),
                po.getCreatedAt() == null ? review.createdAt() : po.getCreatedAt().toInstant(ZoneOffset.UTC));
    }
}
