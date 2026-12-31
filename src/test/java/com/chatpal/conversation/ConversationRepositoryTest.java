package com.chatpal.conversation;

import static org.assertj.core.api.Assertions.assertThat;

import com.chatpal.user.User;
import com.chatpal.user.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ConversationRepositoryTest {

    @Autowired
    private UserRepository users;
    @Autowired
    private ConversationRepository conversations;
    @Autowired
    private ConversationMemberRepository members;
    @Autowired
    private EntityManager entityManager;

    @Test
    void findsAPrivateChatByItsPair() {
        User asha = users.save(new User("asha", "Asha", "hash"));
        User ravi = users.save(new User("ravi", "Ravi", "hash"));
        Conversation chat = conversations.saveAndFlush(Conversation.privateChat(asha, ravi));
        entityManager.clear();

        Conversation found = conversations.findByPrivateKey(asha.getId() + ":" + ravi.getId()).orElseThrow();

        assertThat(found.getId()).isEqualTo(chat.getId());
        assertThat(found.getType()).isEqualTo(ConversationType.PRIVATE);
    }

    @Test
    void remembersEachMembersRoleAndReadPosition() {
        User asha = users.save(new User("asha", "Asha", "hash"));
        User ravi = users.save(new User("ravi", "Ravi", "hash"));
        Conversation group = conversations.save(Conversation.group("Trip", asha));
        group.nextSeq();
        members.save(new ConversationMember(group, asha, MemberRole.ADMIN)).markReadUpTo(1);
        members.save(new ConversationMember(group, ravi, MemberRole.MEMBER));
        entityManager.flush();
        entityManager.clear();

        ConversationMember savedAsha = members.findById(new MemberId(group.getId(), asha.getId())).orElseThrow();
        ConversationMember savedRavi = members.findById(new MemberId(group.getId(), ravi.getId())).orElseThrow();

        assertThat(savedAsha.getRole()).isEqualTo(MemberRole.ADMIN);
        assertThat(savedAsha.getLastReadSeq()).isEqualTo(1);
        assertThat(savedRavi.getRole()).isEqualTo(MemberRole.MEMBER);
        assertThat(savedRavi.getLastReadSeq()).isZero();
        assertThat(savedRavi.getUser().getUsername()).isEqualTo("ravi");
    }
}
