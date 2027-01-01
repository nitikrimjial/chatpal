package com.chatpal.user;

import com.chatpal.email.EmailAddress;
import com.chatpal.email.MailDomains;
import com.chatpal.security.CurrentUser;
import com.chatpal.security.PasswordRules;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

/** The login and register pages. Logging out is handled by Spring Security. */
@Controller
public class AuthController {

    static final String TOO_MANY_GUESSES = "Too many wrong passwords. Wait 15 minutes, then try again.";

    private final UserService users;
    private final LoginStarter logins;
    private final EmailCodeService codes;
    private final CodeCookie codeCookie;
    private final PasswordRules passwordRules;
    private final MailDomains domains;

    AuthController(UserService users, LoginStarter logins, EmailCodeService codes, CodeCookie codeCookie,
            PasswordRules passwordRules, MailDomains domains) {
        this.users = users;
        this.logins = logins;
        this.codes = codes;
        this.codeCookie = codeCookie;
        this.passwordRules = passwordRules;
        this.domains = domains;
    }

    @GetMapping("/login")
    public String loginPage(@AuthenticationPrincipal CurrentUser user) {
        return user == null ? "login" : "redirect:/";
    }

    @PostMapping("/login")
    public String login(@RequestParam(defaultValue = "") String username, @RequestParam(defaultValue = "") String password,
            HttpServletRequest request, HttpServletResponse response, Model model) {
        try {
            Optional<User> user = logins.check(username, password, request);
            if (user.isPresent()) {
                return logins.logIn(user.get(), response);
            }
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            model.addAttribute("error", "Those details don't match an account. Check both and try again.");
        } catch (LoginStarter.TooManyGuesses e) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            model.addAttribute("error", TOO_MANY_GUESSES);
        }
        model.addAttribute("username", username);
        return "login";
    }

    @GetMapping("/register")
    public String registerPage(@AuthenticationPrincipal CurrentUser user) {
        return user == null ? "register" : "redirect:/";
    }

    /** Creates nothing yet: the account follows once the emailed code is entered. */
    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") RegisterForm form, BindingResult result,
            HttpServletRequest request, HttpServletResponse response, Model model) {
        if (!result.hasFieldErrors("username") && users.isTaken(form.username())) {
            result.rejectValue("username", "taken", taken(form.username()));
        }
        emailProblem(form.email(), domains).ifPresent(problem -> result.rejectValue("email", "invalid", problem));
        passwordRules.problem(form.password(), form.displayName(), form.username(), form.email())
                .ifPresent(problem -> result.rejectValue("password", "weak", problem));
        HttpStatus status = HttpStatus.UNPROCESSABLE_CONTENT;
        if (!result.hasErrors()) {
            try {
                codeCookie.set(response, codes.start(EmailCode.toRegister(form.email(), form.username(), form.displayName(),
                        users.hash(form.password())), request.getRemoteAddr()));
                return "redirect:/verify";
            } catch (EmailCodeException e) {
                status = e.getStatus();
                model.addAttribute("error", e.getMessage());
            }
        }
        return registerAgain(status, result, response, model);
    }

    /** What is wrong with a username someone is still typing, or nothing. */
    @GetMapping(value = "/register/username", produces = MediaType.TEXT_PLAIN_VALUE + ";charset=UTF-8")
    @ResponseBody
    public String usernameProblem(@RequestParam("name") String typed) {
        String username = UserService.normalize(typed);
        if (!username.matches(UserService.USERNAME)) {
            return UserService.USERNAME_HELP;
        }
        return users.isTaken(username) ? taken(username) : "";
    }

    static String taken(String username) {
        return "“" + username + "” is taken. Try another one";
    }

    static Optional<String> emailProblem(String email, MailDomains domains) {
        if (!EmailAddress.isValid(email)) {
            return Optional.of("Enter an email address like name@example.com");
        }
        String domain = EmailAddress.domain(email);
        return domains.canReceiveMail(domain) ? Optional.empty()
                : Optional.of("“" + domain + "” can't receive email. Check the spelling");
    }

    static String registerAgain(HttpStatus status, BindingResult result, HttpServletResponse response, Model model) {
        response.setStatus(status.value());
        model.addAttribute("errors", messagesByField(result));
        return "register";
    }

    static Map<String, String> messagesByField(BindingResult result) {
        return result.getFieldErrors().stream()
                .collect(Collectors.toMap(FieldError::getField, FieldError::getDefaultMessage, (first, second) -> first));
    }
}
