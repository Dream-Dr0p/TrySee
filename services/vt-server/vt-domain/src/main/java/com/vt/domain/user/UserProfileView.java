package com.vt.domain.user;

import com.vt.domain.interest.InterestTag;

import java.util.List;

/**
 * 资料读模型。avatarVersion 为头像摘要前 8 位，未上传时为 null。
 */
public record UserProfileView(String publicId, String nickname, String bio, String avatarVersion,
                              boolean profileCompleted, List<InterestTag> interests) {
}
