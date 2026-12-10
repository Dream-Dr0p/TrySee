package com.vt.web.user;

import com.vt.application.interest.InterestTagService;
import com.vt.domain.interest.InterestTag;
import com.vt.web.api.InterestTagApi;
import com.vt.web.common.ErrorCode;
import com.vt.web.common.TraceIdFilter;
import com.vt.web.dto.TagListResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户端可选兴趣词：只返回启用项。
 */
@RestController
public class InterestTagController implements InterestTagApi {

    private final InterestTagService interestTagService;

    public InterestTagController(InterestTagService interestTagService) {
        this.interestTagService = interestTagService;
    }

    @Override
    public ResponseEntity<TagListResponse> listEnabledInterestTags() {
        List<com.vt.web.dto.InterestTag> tags = interestTagService.listEnabled().stream()
                .map(InterestTagController::toDto)
                .toList();
        TagListResponse response = new TagListResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(tags);
        return ResponseEntity.ok(response);
    }

    private static com.vt.web.dto.InterestTag toDto(InterestTag tag) {
        com.vt.web.dto.InterestTag dto = new com.vt.web.dto.InterestTag();
        dto.setPublicId(tag.publicId());
        dto.setCode(tag.code());
        dto.setName(tag.nameZh());
        dto.setNameEn(tag.nameEn());
        dto.setEnabled(tag.enabled());
        return dto;
    }
}
