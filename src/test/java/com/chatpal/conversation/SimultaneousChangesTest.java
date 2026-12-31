package com.chatpal.conversation;

import static com.chatpal.ApiTest.idIn;
import static com.chatpal.ApiTest.signedIn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chatpal.user.User;
import com.chatpal.user.UserRepository;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

/** Uses real, committed transactions, so it cleans up after itself instead of rolling back. */
@SpringBootTest
@AutoConfigureMockMvc
class SimultaneousChangesTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private UserRepository users;
    @Autowired
    private ConversationMemberRepository members;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private TransactionTemplate transaction;

    private User asha;
    private User ravi;
    private User meera;

    @BeforeEach
    void createPeople() {
        asha = users.save(new User("together_asha", "Asha", "hash"));
        ravi = users.save(new User("together_ravi", "Ravi", "hash"));
        meera = users.save(new User("together_meera", "Meera", "hash"));
    }

    @AfterEach
    void removeCommittedRows() {
        List<Long> people = List.of(asha.getId(), ravi.getId(), meera.getId());
        transaction.executeWithoutResult(status -> {
            for (String delete : List.of(
                    "delete from ConversationMember m where m.conversation.id in "
                            + "(select c.id from Conversation c where c.createdBy.id in :people)",
                    "delete from Conversation c where c.createdBy.id in :people",
                    "delete from User u where u.id in :people")) {
                entityManager.createQuery(delete).setParameter("people", people).executeUpdate();
            }
        });
    }

    @RepeatedTest(5)
    void twoPeopleOpeningTheSameChatShareOne() throws Exception {
        List<Callable<Long>> requests = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            requests.add(() -> open(asha, ravi));
            requests.add(() -> open(ravi, asha));
        }

        Set<Long> chats = new HashSet<>(together(requests));

        assertThat(chats).hasSize(1);
        assertThat(rolesIn(chats.iterator().next())).hasSize(2);
    }

    // Many rounds, because this has failed on TiDB in only one round out of ten.
    @RepeatedTest(50)
    void peopleCanAddEachOtherToNewGroupsAtTheSameMoment() throws Exception {
        List<Callable<Long>> requests = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            requests.add(() -> createGroup(asha, ravi, meera));
            requests.add(() -> createGroup(ravi, meera, asha));
            requests.add(() -> createGroup(meera, asha, ravi));
        }

        for (long groupId : together(requests)) {
            assertThat(rolesIn(groupId)).containsExactlyInAnyOrder(MemberRole.ADMIN, MemberRole.MEMBER, MemberRole.MEMBER);
        }
    }

    @RepeatedTest(5)
    void aGroupStillHasAnAdminWhenTheAdminAndTheNextInLineLeaveTogether() throws Exception {
        long groupId = createGroup(asha, ravi);
        send(asha, post("/api/conversations/" + groupId + "/members"), "{\"userIds\": [" + meera.getId() + "]}")
                .andExpect(status().isOk());

        together(List.of(() -> leave(asha, groupId), () -> leave(ravi, groupId)));

        assertThat(rolesIn(groupId)).containsExactly(MemberRole.ADMIN);
    }

    @Test
    void becomingAdminDoesNotUndoWhatWasReadMeanwhile() throws Exception {
        long groupId = createGroup(asha, ravi);
        MemberId ravis = new MemberId(groupId, ravi.getId());

        transaction.executeWithoutResult(status -> {
            ConversationMember loadedEarlier = members.findById(ravis).orElseThrow();
            CompletableFuture.runAsync(() -> transaction.executeWithoutResult(
                    other -> members.moveReadPosition(groupId, ravi.getId(), 7))).join();
            loadedEarlier.makeAdmin();
        });

        ConversationMember saved = members.findById(ravis).orElseThrow();
        assertThat(saved.getRole()).isEqualTo(MemberRole.ADMIN);
        assertThat(saved.getLastReadSeq()).isEqualTo(7);
    }

    private long open(User user, User other) throws Exception {
        return idIn(send(user, post("/api/conversations/private"), "{\"userId\": " + other.getId() + "}")
                .andExpect(status().isOk()));
    }

    private long createGroup(User creator, User... others) throws Exception {
        List<Long> ids = Arrays.stream(others).map(User::getId).toList();
        return idIn(send(creator, post("/api/conversations/group"), "{\"name\": \"Trip\", \"memberIds\": " + ids + "}")
                .andExpect(status().isCreated()));
    }

    private Void leave(User user, long groupId) throws Exception {
        mvc.perform(signedIn(user, delete("/api/conversations/" + groupId + "/members/" + user.getId())))
                .andExpect(status().isNoContent());
        return null;
    }

    private ResultActions send(User user, MockHttpServletRequestBuilder request, String json) throws Exception {
        return mvc.perform(signedIn(user, request.contentType(MediaType.APPLICATION_JSON).content(json)));
    }

    private List<MemberRole> rolesIn(long conversationId) {
        return entityManager.createQuery("select m.role from ConversationMember m where m.conversation.id = :id", MemberRole.class)
                .setParameter("id", conversationId).getResultList();
    }

    private static <T> List<T> together(List<Callable<T>> requests) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(requests.size())) {
            List<Future<T>> running = new ArrayList<>();
            for (Callable<T> request : requests) {
                running.add(pool.submit(() -> {
                    start.await();
                    return request.call();
                }));
            }
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> result : running) {
                results.add(result.get());
            }
            return results;
        }
    }
}
