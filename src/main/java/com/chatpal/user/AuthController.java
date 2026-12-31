package com.chatpal.user;

import com.chatpal.security.CurrentUser;
import com.chatpal.security.LoginCookie;
import com.chatpal.security.LoginRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** The login and register pages. Logging out is handled by Spring Security. */
@Controller
public class AuthController {

    private final UserService users;
    private final LoginCookie loginCookie;
    private final LoginRateLimiter limiter;

    public AuthController(UserService users, LoginCookie loginCookie, LoginRateLimiter limiter) {
        this.users = users;
        this.loginCookie = loginCookie;
        this.limiter = limiter;
    }

    @GetMapping("/login")
    public String loginPage(@AuthenticationPrincipal CurrentUser user) {
        return user == null ? "login" : "redirect:/";
    }

    @PostMapping("/login")
    public String login(@RequestParam(defaultValue = "") String username, @RequestParam(defaultValue = "") String password,
            HttpServletRequest request, HttpServletResponse response, Model model) {
        String name = UserService.loginName(username);
        String address = request.getRemoteAddr();
        if (limiter.isBlocked(name, address)) {
            return loginFailed(HttpStatus.TOO_MANY_REQUESTS, "Too many wrong passwords. Wait 15 minutes, then try again.",
                    username, response, model);
        }
        Optional<User> user = users.authenticate(name, password);
        if (user.isEmpty()) {
            limiter.recordFailure(name, address);
            return loginFailed(HttpStatus.UNAUTHORIZED, "That username and password don't match. Check both and try again.",
                    username, response, model);
        }
        limiter.recordSuccess(name, address);
        return logIn(user.get(), response);
    }

    @GetMapping("/register")
    public String registerPage(@AuthenticationPrincipal CurrentUser user) {
        return user == null ? "register" : "redirect:/";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") RegisterForm form, BindingResult result,
            HttpServletResponse response, Model model) {
        if (!result.hasErrors()) {
            try {
                return logIn(users.register(form), response);
            } catch (UsernameTakenException e) {
                result.rejectValue("username", "taken", "“" + form.username() + "” is taken. Try another one");
            }
        }
        response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        model.addAttribute("errors", messagesByField(result));
        return "register";
    }

    private String logIn(User user, HttpServletResponse response) {
        loginCookie.set(response, new CurrentUser(user.getId(), user.getUsername()));
        return "redirect:/";
    }

    private static String loginFailed(HttpStatus status, String error, String username, HttpServletResponse response, Model model) {
        response.setStatus(status.value());
        model.addAttribute("error", error);
        model.addAttribute("username", username);
        return "login";
    }

    private static Map<String, String> messagesByField(BindingResult result) {
        return result.getFieldErrors().stream()
                .collect(Collectors.toMap(FieldError::getField, FieldError::getDefaultMessage, (first, second) -> first));
    }
}
