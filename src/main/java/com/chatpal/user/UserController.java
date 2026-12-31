package com.chatpal.user;

import com.chatpal.security.CurrentUser;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UserController {

    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @GetMapping("/api/users")
    public List<UserView> search(@AuthenticationPrincipal CurrentUser current, @RequestParam("q") String text) {
        return users.search(text, current.id());
    }
}
