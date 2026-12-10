package com.vt.application.interest;

import com.github.f4b6a3.ulid.UlidCreator;
import com.vt.application.port.AuditLogger;
import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;
import com.vt.domain.interest.InterestTag;
import com.vt.domain.interest.InterestTagRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 管理端兴趣词：新增、修改、停用/启用，全部写审计日志。不提供删除。
 */
@Service
public class AdminInterestService {

    private final InterestTagRepository interestTagRepository;
    private final AuditLogger auditLogger;

    public AdminInterestService(InterestTagRepository interestTagRepository, AuditLogger auditLogger) {
        this.interestTagRepository = interestTagRepository;
        this.auditLogger = auditLogger;
    }

    public InterestPageResult page(String keyword, Integer afterSort, Long afterId, int limit) {
        List<InterestTag> rows = interestTagRepository.findPage(keyword, afterSort, afterId, limit + 1);
        boolean hasMore = rows.size() > limit;
        List<InterestTag> items = hasMore ? rows.subList(0, limit) : rows;
        if (items.isEmpty()) {
            return new InterestPageResult(items, false, null, null);
        }
        InterestTag last = items.get(items.size() - 1);
        return new InterestPageResult(items, hasMore, last.sort(), last.id());
    }

    @Transactional
    public InterestTag create(String code, String nameZh, String nameEn, long adminId) {
        if (interestTagRepository.findByCode(code).isPresent()) {
            throw new DomainException(DomainError.STATE_CONFLICT, "兴趣词编码已存在");
        }
        InterestTag tag = InterestTag.create(UlidCreator.getUlid().toString(), code, nameZh, nameEn,
                interestTagRepository.nextSort());
        InterestTag saved;
        try {
            saved = interestTagRepository.create(tag);
        } catch (DuplicateKeyException ex) {
            throw new DomainException(DomainError.STATE_CONFLICT, "兴趣词编码已存在");
        }
        auditLogger.log("ADMIN", adminId, "INTEREST_TAG_CREATE", "INTEREST_TAG",
                saved.publicId(), null, "{\"enabled\":true}");
        return saved;
    }

    @Transactional
    public InterestTag update(String publicId, String nameZh, String nameEn, Boolean enabled, long adminId) {
        InterestTag tag = interestTagRepository.findByPublicId(publicId)
                .orElseThrow(() -> new DomainException(DomainError.NOT_FOUND, "兴趣词不存在"));
        boolean wasEnabled = tag.enabled();
        if (nameZh != null || nameEn != null) {
            tag.rename(nameZh == null ? tag.nameZh() : nameZh, nameEn == null ? tag.nameEn() : nameEn);
        }
        boolean targetEnabled = enabled == null ? wasEnabled : enabled;
        tag.changeEnabled(targetEnabled);
        interestTagRepository.update(tag);

        if (wasEnabled != targetEnabled) {
            String action = targetEnabled ? "INTEREST_TAG_ENABLE" : "INTEREST_TAG_DISABLE";
            auditLogger.log("ADMIN", adminId, action, "INTEREST_TAG", publicId,
                    "{\"enabled\":" + wasEnabled + "}", "{\"enabled\":" + targetEnabled + "}");
        } else {
            auditLogger.log("ADMIN", adminId, "INTEREST_TAG_UPDATE", "INTEREST_TAG", publicId,
                    null, "{\"nameZh\":\"" + jsonEscape(tag.nameZh())
                            + "\",\"nameEn\":\"" + jsonEscape(tag.nameEn()) + "\"}");
        }
        return tag;
    }

    private static String jsonEscape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
