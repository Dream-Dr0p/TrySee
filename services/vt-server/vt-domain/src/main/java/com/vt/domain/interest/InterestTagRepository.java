package com.vt.domain.interest;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 兴趣词仓储端口。管理端只允许停用（enabled=false），不做物理删除。
 */
public interface InterestTagRepository {

    List<InterestTag> findEnabled();

    List<InterestTag> findByPublicIds(Collection<String> publicIds);

    Optional<InterestTag> findByPublicId(String publicId);

    Optional<InterestTag> findByCode(String code);

    /** 按 sort,id 升序取一页，size 由调用方决定（通常 limit+1）。 */
    List<InterestTag> findPage(String keyword, Integer afterSort, Long afterId, int size);

    InterestTag create(InterestTag tag);

    void update(InterestTag tag);

    int nextSort();
}
