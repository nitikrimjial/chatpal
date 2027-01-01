package com.chatpal.profile;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chatpal.ApiTest;
import com.chatpal.user.User;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;

class ProfileTest extends ApiTest {

    private static final String BLOG = link("Blog", "https://blog.example/about?me=1");

    private User asha;
    private User ravi;

    @BeforeEach
    void createPeople() {
        asha = user("profile_asha", "Asha K");
        asha.setEmail("asha.profile@example.com");
        ravi = user("profile_ravi", "Ravi S");
    }

    @Test
    void isEmptyExceptForTheNamesAtFirst() throws Exception {
        profileOf(asha, ravi).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(asha.getId()))
                .andExpect(jsonPath("$.username").value("profile_asha"))
                .andExpect(jsonPath("$.displayName").value("Asha K"))
                .andExpect(jsonPath("$.about").value(""))
                .andExpect(jsonPath("$.links", hasSize(0)));
    }

    @Test
    void showsOthersWhatItsOwnerSaved() throws Exception {
        save(asha, "  Asha Kumar ", " Teacher.\\nHiker. ", BLOG, link("Shop", "https://shop.example"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.displayName").value("Asha Kumar"));

        profileOf(asha, ravi)
                .andExpect(jsonPath("$.displayName").value("Asha Kumar"))
                .andExpect(jsonPath("$.about").value("Teacher.\nHiker."))
                .andExpect(jsonPath("$.links[*].label", contains("Blog", "Shop")))
                .andExpect(jsonPath("$.links[0].address").value("https://blog.example/about?me=1"));
    }

    @Test
    void replacesEarlierLinks() throws Exception {
        save(asha, "Asha", "", BLOG, link("Shop", "https://shop.example"));
        save(asha, "Asha", "", link("Shop", "https://shop.example"));

        profileOf(asha, ravi).andExpect(jsonPath("$.links[*].label", contains("Shop")));
    }

    @Test
    void neverShowsTheEmail() throws Exception {
        profileOf(asha, ravi).andExpect(status().isOk())
                .andExpect(content().string(Matchers.not(Matchers.containsString("asha.profile"))));
    }

    @Test
    void needsAnExistingPerson() throws Exception {
        as(ravi, get("/api/users/0/profile")).andExpect(status().isNotFound()).andExpect(jsonPath("$.detail").isNotEmpty());
    }

    @Test
    void needsAName() throws Exception {
        save(asha, "   ", "").andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value("Enter your name"));
        save(asha, "a".repeat(61), "").andExpect(status().isBadRequest());

        profileOf(asha, ravi).andExpect(jsonPath("$.displayName").value("Asha K"));
    }

    @Test
    void keepsTheAboutTextShort() throws Exception {
        save(asha, "Asha", "a".repeat(200)).andExpect(status().isOk());
        save(asha, "Asha", "a".repeat(201)).andExpect(status().isBadRequest());
    }

    @Test
    void holdsAtMostFiveLinks() throws Exception {
        save(asha, "Asha", "", links(5)).andExpect(status().isOk());
        save(asha, "Asha", "", links(6)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Add at most 5 links"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "blog.example", "http://blog.example", "javascript:alert(1)", "https://", "https:blog.example",
            "https://asha@blog.example", "https://blog.example:pass@evil.example", "https://blog .example", "https://blog",
            "data:text/html,hi"})
    void refusesAddressesThatAreNotPlainSecureWebsites(String address) throws Exception {
        save(asha, "Asha", "", link("Blog", address)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Enter a web address that starts with https://"));
    }

    @Test
    void needsALabelForEachLink() throws Exception {
        save(asha, "Asha", "", link("  ", "https://blog.example")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Give each link a name"));
        save(asha, "Asha", "", link("a".repeat(31), "https://blog.example")).andExpect(status().isBadRequest());
    }

    private ResultActions profileOf(User person, User viewer) throws Exception {
        return as(viewer, get("/api/users/" + person.getId() + "/profile"));
    }

    private ResultActions save(User user, String name, String about, String... links) throws Exception {
        return as(user, put("/api/me/profile"), "{\"displayName\": \"%s\", \"about\": \"%s\", \"links\": [%s]}"
                .formatted(name, about, String.join(",", links)));
    }

    private static String links(int number) {
        return IntStream.range(0, number).mapToObj(i -> link("Link " + i, "https://blog.example/" + i))
                .collect(Collectors.joining(","));
    }

    private static String link(String label, String address) {
        return "{\"label\": \"%s\", \"address\": \"%s\"}".formatted(label, address);
    }
}
