package com.vt.web.admin;

import com.vt.application.interest.AdminInterestService;
import com.vt.application.interest.InterestPageResult;
import com.vt.domain.interest.InterestTag;
import com.vt.web.api.AdminInterestApi;
import com.vt.web.common.BizException;
import com.vt.web.common.CursorCodec;
import com.vt.web.common.ErrorCode;
import com.vt.web.common.TraceIdFilter;
import com.vt.web.dto.CreateInterestRequest;
import com.vt.web.dto.InterestPage;
import com.vt.web.dto.TagPageResponse;
import com.vt.web.dto.TagResponse;
import com.vt.web.dto.UpdateInterestRequest;
import com.vt.web.security.AuthPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端兴趣词：新增、修改、停用/启用；没有删除接口。
 */
@RestController
public class AdminInterestController implements AdminInterestApi {

    private final AdminInterestService adminInterestService;
    private final CursorCodec cursorCodec;

    public AdminInterestController(AdminInterestService adminInterestService, CursorCodec cursorCodec) {
        this.adminInterestService = adminInterestService;
        this.cursorCodec = cursorCodec;
    }

    @Override
    public ResponseEntity<TagPageResponse> listInterests(String cursor, Integer limit, String keyword) {
        int pageSize = limit == null ? 20 : limit;
        Integer afterSort = null;
        Long afterId = null;
        if (cursor != null && !cursor.isBlank()) {
            CursorCodec.Cursor decoded = cursorCodec.decode(cursor);
            try {
                afterSort = Integer.valueOf(decoded.sortKey());
                afterId = Long.valueOf(decoded.id());
            } catch (NumberFormatException ex) {
                throw new BizException(ErrorCode.PARAM_INVALID, "游标格式错误");
            }
        }

        InterestPageResult result = adminInterestService.page(keyword, afterSort, afterId, pageSize);
        InterestPage page = new InterestPage();
        page.setItems(result.items().stream().map(AdminInterestController::toDto).toList());
        page.setHasMore(result.hasMore());
        if (result.hasMore() && result.nextSort() != null && result.nextId() != null) {
            page.setNextCursor(cursorCodec.encode(
                    String.valueOf(result.nextSort()), String.valueOf(result.nextId())));
        }

        TagPageResponse response = new TagPageResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(page);
        return ResponseEntity.ok(response);
    }

    @Override
    public ResponseEntity<TagResponse> createInterest(CreateInterestRequest request) {
        InterestTag tag = adminInterestService.create(
                request.getCode(), request.getNameZh(), request.getNameEn(), currentAdminId());
        TagResponse response = new TagResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(toDto(tag));
        return ResponseEntity.ok(response);
    }

    @Override
    public ResponseEntity<TagResponse> updateInterest(String publicId, UpdateInterestRequest request) {
        InterestTag tag = adminInterestService.update(
                publicId, request.getNameZh(), request.getNameEn(), request.getEnabled(), currentAdminId());
        TagResponse response = new TagResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(toDto(tag));
        return ResponseEntity.ok(response);
    }

    private long currentAdminId() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthPrincipal principal)) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return principal.id();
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
