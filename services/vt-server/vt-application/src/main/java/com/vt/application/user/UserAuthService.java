package com.vt.application.user;

import com.github.f4b6a3.ulid.UlidCreator;
import com.vt.application.port.PhoneCipher;
import com.vt.application.port.TokenInvalidException;
import com.vt.application.port.TokenService;
import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;
import com.vt.domain.user.User;
import com.vt.domain.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/**
 * 登录即注册、刷新、退出登录的编排。
 */
@Service
public class UserAuthService {

    private static final String USER_ROLE = "USER";

    private final UserRepository userRepository;
    private final PhoneCipher phoneCipher;
    private final SmsCodeService smsCodeService;
    private final TokenService tokenService;

    public UserAuthService(UserRepository userRepository, PhoneCipher phoneCipher,
                           SmsCodeService smsCodeService, TokenService tokenService) {
        this.userRepository = userRepository;
        this.phoneCipher = phoneCipher;
        this.smsCodeService = smsCodeService;
        this.tokenService = tokenService;
    }

    @Transactional
    public AuthResult login(String phone, String code) {
        smsCodeService.verify(phone, code);
        String phoneHash = phoneCipher.hash(phone);
        User user = userRepository.findByPhoneHash(phoneHash)
                .orElseGet(() -> userRepository.create(User.register(
                        UlidCreator.getUlid().toString(), phoneHash, phoneCipher.encrypt(phone))));
        if (user.isBanned()) {
            throw new DomainException(DomainError.STATE_CONFLICT, "账号已被禁用");
        }
        return issue(user);
    }

    public AuthResult refresh(String refreshToken) {
        TokenService.Claims claims;
        try {
            claims = tokenService.parse(refreshToken);
        } catch (TokenInvalidException ex) {
            throw new DomainException(DomainError.UNAUTHORIZED);
        }
        if (!claims.refresh() || !"user".equals(claims.clientType())) {
            throw new DomainException(DomainError.UNAUTHORIZED);
        }
        User user = userRepository.findById(claims.userId())
                .orElseThrow(() -> new DomainException(DomainError.UNAUTHORIZED));
        if (user.tokenVersion() != claims.tokenVersion()) {
            throw new DomainException(DomainError.UNAUTHORIZED);
        }
        return issue(user);
    }

    @Transactional
    public void logout(long userId) {
        userRepository.incrementTokenVersion(userId);
    }

    private AuthResult issue(User user) {
        TokenService.IssuedToken token = tokenService.issue(
                TokenService.CLIENT_USER, user.id(), user.publicId(), Set.of(USER_ROLE), user.tokenVersion());
        boolean completed = user.hasNickname() && userRepository.countInterests(user.id()) >= 1;
        return new AuthResult(token.accessToken(), token.refreshToken(), token.expiresInSeconds(), completed);
    }
}
