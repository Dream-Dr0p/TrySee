package com.vt.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.vt.domain.interest.InterestTag;
import com.vt.domain.interest.InterestTagRepository;
import com.vt.infrastructure.persistence.mapper.InterestTagMapper;
import com.vt.infrastructure.persistence.po.InterestTagPO;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public class InterestTagRepositoryImpl implements InterestTagRepository {

    private final InterestTagMapper mapper;

    public InterestTagRepositoryImpl(InterestTagMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public List<InterestTag> findEnabled() {
        return mapper.selectList(Wrappers.<InterestTagPO>lambdaQuery()
                        .eq(InterestTagPO::getEnabled, true)
                        .isNull(InterestTagPO::getDeletedAt)
                        .orderByAsc(InterestTagPO::getSort, InterestTagPO::getId))
                .stream().map(this::toDomain).toList();
    }

    @Override
    public List<InterestTag> findByPublicIds(Collection<String> publicIds) {
        if (publicIds.isEmpty()) {
            return List.of();
        }
        return mapper.selectList(Wrappers.<InterestTagPO>lambdaQuery()
                        .in(InterestTagPO::getPublicId, publicIds)
                        .isNull(InterestTagPO::getDeletedAt))
                .stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<InterestTag> findByPublicId(String publicId) {
        InterestTagPO po = mapper.selectOne(Wrappers.<InterestTagPO>lambdaQuery()
                .eq(InterestTagPO::getPublicId, publicId)
                .isNull(InterestTagPO::getDeletedAt));
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public Optional<InterestTag> findByCode(String code) {
        InterestTagPO po = mapper.selectOne(Wrappers.<InterestTagPO>lambdaQuery()
                .eq(InterestTagPO::getCode, code)
                .isNull(InterestTagPO::getDeletedAt));
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<InterestTag> findPage(String keyword, Integer afterSort, Long afterId, int size) {
        var wrapper = Wrappers.<InterestTagPO>lambdaQuery().isNull(InterestTagPO::getDeletedAt);
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(InterestTagPO::getCode, keyword)
                    .or().like(InterestTagPO::getNameZh, keyword)
                    .or().like(InterestTagPO::getNameEn, keyword));
        }
        if (afterSort != null && afterId != null) {
            wrapper.and(w -> w.gt(InterestTagPO::getSort, afterSort)
                    .or(nested -> nested.eq(InterestTagPO::getSort, afterSort)
                            .gt(InterestTagPO::getId, afterId)));
        }
        wrapper.orderByAsc(InterestTagPO::getSort, InterestTagPO::getId).last("LIMIT " + size);
        return mapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    @Override
    public InterestTag create(InterestTag tag) {
        InterestTagPO po = new InterestTagPO();
        po.setPublicId(tag.publicId());
        po.setCode(tag.code());
        po.setNameZh(tag.nameZh());
        po.setNameEn(tag.nameEn());
        po.setSort(tag.sort());
        po.setEnabled(tag.enabled());
        mapper.insert(po);
        return toDomain(po);
    }

    @Override
    public void update(InterestTag tag) {
        InterestTagPO po = new InterestTagPO();
        po.setId(tag.id());
        po.setNameZh(tag.nameZh());
        po.setNameEn(tag.nameEn());
        po.setEnabled(tag.enabled());
        mapper.updateById(po);
    }

    @Override
    public int nextSort() {
        return mapper.maxSort() + 10;
    }

    private InterestTag toDomain(InterestTagPO po) {
        return InterestTag.restore(
                po.getId(),
                po.getPublicId(),
                po.getCode(),
                po.getNameZh(),
                po.getNameEn(),
                po.getSort() == null ? 0 : po.getSort(),
                Boolean.TRUE.equals(po.getEnabled()));
    }
}
