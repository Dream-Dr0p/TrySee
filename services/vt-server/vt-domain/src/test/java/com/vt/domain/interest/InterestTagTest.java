package com.vt.domain.interest;

import com.vt.domain.common.DomainException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InterestTagTest {

    @Test
    void createDefaultsToEnabled() {
        InterestTag tag = InterestTag.create("01HTAG00000000000000000001", "coffee", "咖啡", "Coffee", 10);

        assertThat(tag.enabled()).isTrue();
        assertThat(tag.nameZh()).isEqualTo("咖啡");
        assertThat(tag.nameEn()).isEqualTo("Coffee");
    }

    @Test
    void renameAndDisableChangeState() {
        InterestTag tag = InterestTag.create("01HTAG00000000000000000001", "coffee", "咖啡", "Coffee", 10);

        tag.rename("咖啡文化", "Coffee Culture");
        tag.changeEnabled(false);

        assertThat(tag.nameZh()).isEqualTo("咖啡文化");
        assertThat(tag.nameEn()).isEqualTo("Coffee Culture");
        assertThat(tag.enabled()).isFalse();
    }

    @Test
    void createRejectsBlankName() {
        assertThatThrownBy(() -> InterestTag.create("01HTAG00000000000000000001", "coffee", " ", "Coffee", 10))
                .isInstanceOf(DomainException.class);
    }
}
