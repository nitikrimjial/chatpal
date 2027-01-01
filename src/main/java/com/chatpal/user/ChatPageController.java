package com.chatpal.user;

import com.chatpal.security.CurrentUser;
import com.chatpal.security.LoginCookie;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** The page people chat on. Its scripts load the conversations through the API. */
@Controller
public class ChatPageController {

    private final UserRepository users;
    private final LoginCookie loginCookie;

    public ChatPageController(UserRepository users, LoginCookie loginCookie) {
        this.users = users;
        this.loginCookie = loginCookie;
    }

    @GetMapping("/")
    public String chat(@AuthenticationPrincipal CurrentUser current, HttpServletResponse response, Model model) {
        Optional<User> user = users.findById(current.id());
        if (user.isEmpty()) {
            // The token is valid but the account is gone, so the login page must not send them back here.
            loginCookie.clear(response);
            return "redirect:/login";
        }
        model.addAttribute("userId", user.get().getId());
        model.addAttribute("displayName", user.get().getDisplayName());
        model.addAttribute("photoVersion", user.get().getPhotoVersion());
        model.addAttribute("username", user.get().getUsername());
        model.addAttribute("appearance", user.get().getAppearance());
        return "chat";
    }
}
