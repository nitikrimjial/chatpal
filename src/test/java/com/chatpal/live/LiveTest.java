package com.chatpal.live;

import com.chatpal.conversation.ConversationService;
import com.chatpal.conversation.ConversationView;
import com.chatpal.security.CurrentUser;
import com.chatpal.security.JwtService;
import com.chatpal.user.User;
import com.chatpal.user.UserRepository;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.transaction.support.TransactionTemplate;

/** Runs a real server with real connections. Data is committed, so each test cleans up after itself. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "chatpal.offline-delay=200ms")
abstract class LiveTest {

    @LocalServerPort
    protected int port;
    @Autowired
    protected ConversationService conversations;
    @Autowired
    protected UserRepository users;
    @Autowired
    private JwtService tokens;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    protected TransactionTemplate transaction;

    private final List<User> people = new ArrayList<>();
    private final List<ChatClient> clients = new ArrayList<>();

    protected User asha;
    protected User ravi;
    protected User meera;

    @BeforeEach
    void createPeople() {
        asha = person("live_asha", "Asha K");
        ravi = person("live_ravi", "Ravi S");
        meera = person("live_meera", "Meera");
    }

    @AfterEach
    void disconnectAndRemoveCommittedRows() {
        clients.forEach(ChatClient::close);
        List<Long> ids = people.stream().map(User::getId).toList();
        transaction.executeWithoutResult(status -> {
            String theirs = "(select c.id from Conversation c where c.createdBy.id in :people)";
            for (String delete : List.of(
                    "delete from Contact c where c.id.ownerId in :people",
                    "delete from Block b where b.id.blockerId in :people",
                    "delete from Message m where m.conversation.id in " + theirs,
                    "delete from ConversationMember m where m.conversation.id in " + theirs,
                    "delete from Conversation c where c.createdBy.id in :people",
                    "delete from User u where u.id in :people")) {
                entityManager.createQuery(delete).setParameter("people", ids).executeUpdate();
            }
        });
    }

    private User person(String username, String displayName) {
        User person = users.save(new User(username, displayName, "hash"));
        people.add(person);
        return person;
    }

    protected ChatClient open(User user) throws Exception {
        ChatClient client = ChatClient.open(port, tokens.issue(new CurrentUser(user.getId(), user.getUsername()), 0));
        clients.add(client);
        return client;
    }

    protected long group(User creator, User... others) {
        return conversations.createGroup(creator.getId(), "Trip", Arrays.stream(others).map(User::getId).toList()).id();
    }

    /** The conversation as the user would find it after loading the page again. */
    protected ConversationView reload(User user, long conversationId) {
        return conversations.list(user.getId()).stream()
                .filter(conversation -> conversation.id() == conversationId).findFirst().orElseThrow();
    }
}
