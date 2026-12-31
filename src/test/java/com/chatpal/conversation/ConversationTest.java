package com.chatpal.conversation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chatpal.user.User;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ConversationTest {

    private final User asha = user(7, "asha");
    private final User ravi = user(12, "ravi");

    @Test
    void aPairGetsTheSameKeyWhoeverStartsTheChat() {
        assertThat(Conversation.privateChat(asha, ravi).getPrivateKey()).isEqualTo("7:12");
        assertThat(Conversation.privateChat(ravi, asha).getPrivateKey()).isEqualTo("7:12");
    }

    @Test
    void aUserCannotStartAPrivateChatWithThemselves() {
        assertThatThrownBy(() -> Conversation.privateChat(asha, asha)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aGroupHasANameAndNoPrivateKey() {
        Conversation group = Conversation.group("Trip", asha);

        assertThat(group.getType()).isEqualTo(ConversationType.GROUP);
        assertThat(group.getName()).isEqualTo("Trip");
        assertThat(group.getPrivateKey()).isNull();
    }

    @Test
    void messageNumbersCountUpFromOne() {
        Conversation group = Conversation.group("Trip", asha);

        assertThat(group.nextSeq()).isEqualTo(1);
        assertThat(group.nextSeq()).isEqualTo(2);
        assertThat(group.getLastSeq()).isEqualTo(2);
    }

    @Test
    void readingNeverMovesBackwards() {
        ConversationMember member = new ConversationMember(chatWithMessages(5), asha, MemberRole.MEMBER);
        member.markReadUpTo(5);

        member.markReadUpTo(3);

        assertThat(member.getLastReadSeq()).isEqualTo(5);
    }

    @Test
    void readingCannotGoPastTheNewestMessage() {
        ConversationMember member = new ConversationMember(chatWithMessages(5), asha, MemberRole.MEMBER);

        member.markReadUpTo(999);

        assertThat(member.getLastReadSeq()).isEqualTo(5);
    }

    private Conversation chatWithMessages(int count) {
        Conversation chat = Conversation.group("Trip", asha);
        for (int i = 0; i < count; i++) {
            chat.nextSeq();
        }
        return chat;
    }

    private static User user(long id, String username) {
        User user = new User(username, username, "hash");
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
