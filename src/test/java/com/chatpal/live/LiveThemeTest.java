package com.chatpal.live;

import static org.assertj.core.api.Assertions.assertThat;

import com.chatpal.common.Theme;
import com.chatpal.live.ChatClient.Event;
import com.chatpal.user.Appearance;
import com.chatpal.user.AppearanceService;
import com.chatpal.user.Brightness;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class LiveThemeTest extends LiveTest {

    @Autowired
    private AppearanceService appearances;

    @Test
    void aChoiceReachesMyOtherPagesAndNobodyElse() throws Exception {
        long trip = group(asha, ravi);
        ChatClient ravis = open(ravi);
        ChatClient first = open(asha);
        ChatClient second = open(asha);
        ravis.next("PRESENCE");

        appearances.change(asha.getId(), new Appearance(Brightness.DARK, Theme.MINT));
        conversations.setTheme(trip, asha.getId(), Theme.ROSE);

        for (ChatClient page : new ChatClient[] {first, second}) {
            Event appearance = page.next("APPEARANCE");
            assertThat(appearance.<String>get("$.data.brightness")).isEqualTo("DARK");
            assertThat(appearance.<String>get("$.data.theme")).isEqualTo("MINT");
            assertThat(page.next("CONVERSATION").<String>get("$.data.theme")).isEqualTo("ROSE");
        }
        assertThat(ravis.soon()).isEmpty();
    }
}
