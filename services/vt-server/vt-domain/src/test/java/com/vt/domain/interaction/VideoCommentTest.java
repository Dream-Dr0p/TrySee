package com.vt.domain.interaction;

import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 评论内容校验、作者删除、回复归属。
 */
class VideoCommentTest {

    private static final long VIDEO = 100L;
    private static final long AUTHOR = 7L;
    private static final long OTHER = 8L;

    @Test
    void blankContentIsRejected() {
        assertThatThrownBy(() -> VideoComment.create("01KCMT00000000000000000001", VIDEO, AUTHOR, null, "   "))
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).error())
                .isEqualTo(DomainError.COMMENT_INVALID);
    }

    @Test
    void contentLongerThanFiveHundredIsRejected() {
        String content = "字".repeat(501);
        assertThatThrownBy(() -> VideoComment.create("01KCMT00000000000000000002", VIDEO, AUTHOR, null, content))
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).error())
                .isEqualTo(DomainError.COMMENT_INVALID);
    }

    @Test
    void contentIsTrimmed() {
        VideoComment comment = VideoComment.create("01KCMT00000000000000000003", VIDEO, AUTHOR, null, "  好看  ");
        assertThat(comment.content()).isEqualTo("好看");
        assertThat(comment.deleted()).isFalse();
    }

    @Test
    void onlyAuthorCanDelete() {
        VideoComment comment = VideoComment.create("01KCMT00000000000000000004", VIDEO, AUTHOR, null, "好看");

        assertThatThrownBy(() -> comment.deleteBy(OTHER))
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).error())
                .isEqualTo(DomainError.NOT_FOUND);

        comment.deleteBy(AUTHOR);
        assertThat(comment.deleted()).isTrue();
    }

    @Test
    void replyMustPointToOneLevelCommentOfSameVideo() {
        VideoComment parent = VideoComment.create("01KCMT00000000000000000005", VIDEO, AUTHOR, null, "一级");
        VideoComment replyOfReply = VideoComment.create("01KCMT00000000000000000006", VIDEO, OTHER,
                parent.id() + 1, "二级");

        VideoComment.requireReplyTarget(parent, VIDEO);
        assertThatThrownBy(() -> VideoComment.requireReplyTarget(parent, VIDEO + 1))
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).error())
                .isEqualTo(DomainError.COMMENT_INVALID);
        assertThatThrownBy(() -> VideoComment.requireReplyTarget(replyOfReply, VIDEO))
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).error())
                .isEqualTo(DomainError.COMMENT_INVALID);
    }

    @Test
    void deletedParentCannotBeReplied() {
        VideoComment parent = VideoComment.create("01KCMT00000000000000000007", VIDEO, AUTHOR, null, "一级");
        parent.deleteBy(AUTHOR);

        assertThatThrownBy(() -> VideoComment.requireReplyTarget(parent, VIDEO))
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).error())
                .isEqualTo(DomainError.COMMENT_INVALID);
    }
}
