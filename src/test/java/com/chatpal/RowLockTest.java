package com.chatpal;

import static org.assertj.core.api.Assertions.assertThat;

import com.chatpal.conversation.ConversationRepository;
import com.chatpal.user.UserRepository;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/** The live database is an older TiDB, which does not understand "for update of" with a table's alias. */
@SpringBootTest(properties =
        "spring.jpa.properties.hibernate.session_factory.statement_inspector=com.chatpal.RowLockTest$SentStatements")
@Transactional
class RowLockTest {

    @Autowired
    private UserRepository users;
    @Autowired
    private ConversationRepository conversations;

    @BeforeEach
    void forgetEarlierStatements() {
        SentStatements.ALL.clear();
    }

    @Test
    void rowsAreLockedInAWayEveryDatabaseUnderstands() {
        users.findLockedById(0L);
        conversations.findLockedById(0L);

        assertThat(SentStatements.ALL).hasSize(2).allMatch(sql -> sql.toLowerCase().strip().endsWith("for update"));
    }

    public static class SentStatements implements StatementInspector {

        static final List<String> ALL = new CopyOnWriteArrayList<>();

        @Override
        public String inspect(String sql) {
            ALL.add(sql);
            return sql;
        }
    }
}
