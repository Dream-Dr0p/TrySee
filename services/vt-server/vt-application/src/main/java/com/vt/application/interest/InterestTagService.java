package com.vt.application.interest;

import com.vt.domain.interest.InterestTag;
import com.vt.domain.interest.InterestTagRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 用户端可选兴趣词：只返回启用项。
 */
@Service
public class InterestTagService {

    private final InterestTagRepository interestTagRepository;

    public InterestTagService(InterestTagRepository interestTagRepository) {
        this.interestTagRepository = interestTagRepository;
    }

    public List<InterestTag> listEnabled() {
        return interestTagRepository.findEnabled();
    }
}
