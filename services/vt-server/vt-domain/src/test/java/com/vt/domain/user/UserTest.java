package com.vt.domain.user;

import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserTest {

    @Test
    void registerStartsWithoutNicknameAndProfileIncomplete() {
        User user = User.register("01HUSER0000000000000000001", "hash", "cipher");

        assertThat(user.hasNickname()).isFalse();
        assertThat(user.nickname()).isEmpty();
        assertThat(user.tokenVersion()).isZero();
        assertThat(user.status()).isZero();
    }

    @Test
    void updateProfileTrimsNicknameAndBio() {
        User user = User.register("01HUSER0000000000000000001", "hash", "cipher");

        user.updateProfile("  阿探  ", "  喜欢城市漫步  ");

        assertThat(user.nickname()).isEqualTo("阿探");
        assertThat(user.bio()).isEqualTo("喜欢城市漫步");
        assertThat(user.hasNickname()).isTrue();
    }

    @Test
    void updateProfileRejectsBlankOrTooLongNickname() {
        User user = User.register("01HUSER0000000000000000001", "hash", "cipher");

        assertThatThrownBy(() -> user.updateProfile("   ", null))
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).error())
                .isEqualTo(DomainError.PARAM_INVALID);

        assertThatThrownBy(() -> user.updateProfile("123456789012345678901", null))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void updateProfileRejectsTooLongBio() {
        User user = User.register("01HUSER0000000000000000001", "hash", "cipher");

        assertThatThrownBy(() -> user.updateProfile("阿探", "x".repeat(201)))
                .isInstanceOf(DomainException.class);
    }
}
