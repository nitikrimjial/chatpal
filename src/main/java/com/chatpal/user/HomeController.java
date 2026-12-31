package com.chatpal.user;

import com.chatpal.security.CurrentUser;
import com.chatpal.security.LoginCookie;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** The first page after logging in. The chat page will take its place. */
@Controller
public class HomeController {

    private final UserRepository users;
    private final LoginCookie loginCookie;

    public HomeController(UserRepository users, LoginCookie loginCookie) {
        this.users = users;
        this.loginCookie = loginCookie;
    }

    @GetMapping("/")
    public String home(@AuthenticationPrincipal CurrentUser current, HttpServletResponse response, Model model) {
        Optional<User> user = users.findById(current.id());
        if (user.isEmpty()) {
            // The token is valid but the account is gone, so the login page must not send them back here.
            loginCookie.clear(response);
            return "redirect:/login";
        }
        model.addAttribute("displayName", user.get().getDisplayName());
        model.addAttribute("username", user.get().getUsername());
        return "home";
    }
}
