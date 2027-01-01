package com.chatpal.user;

import com.chatpal.email.EmailAddress;
import com.chatpal.security.OpenConnections;
import com.chatpal.security.PasswordRules;
import com.chatpal.user.EmailCode.Purpose;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Forgotten passwords. Nothing here may depend on whether the address has an account, or strangers could find out. */
@Controller
public class PasswordResetController {

    private final UserService users;
    private final LoginStarter logins;
    private final EmailCodeService codes;
    private final CodeCookie codeCookie;
    private final PasswordRules passwordRules;
    private final OpenConnections connections;
    private final AccountEmails emails;

    PasswordResetController(UserService users, LoginStarter logins, EmailCodeService codes, CodeCookie codeCookie,
            PasswordRules passwordRules, OpenConnections connections, AccountEmails emails) {
        this.users = users;
        this.logins = logins;
        this.codes = codes;
        this.codeCookie = codeCookie;
        this.passwordRules = passwordRules;
        this.connections = connections;
        this.emails = emails;
    }

    @GetMapping("/forgot")
    public String forgotPage() {
        return "forgot";
    }

    @PostMapping("/forgot")
    public String forgot(@RequestParam(defaultValue = "") String email, HttpServletRequest request,
            HttpServletResponse response, Model model) {
        String address = EmailAddress.normalize(email);
        HttpStatus status = HttpStatus.UNPROCESSABLE_CONTENT;
        if (EmailAddress.isValid(address)) {
            try {
                codeCookie.set(response, codes.start(EmailCode.toResetPassword(address), request.getRemoteAddr()));
                return "redirect:/reset";
            } catch (EmailCodeException e) {
                status = e.getStatus();
                model.addAttribute("error", e.getMessage());
            }
        } else {
            model.addAttribute("emailError", "Enter an email address like name@example.com");
        }
        response.setStatus(status.value());
        model.addAttribute("email", address);
        return "forgot";
    }

    @GetMapping("/reset")
    public String resetPage(HttpServletRequest request, Model model) {
        return waiting(request).map(code -> show(code, model)).orElse("redirect:/forgot");
    }

    @PostMapping("/reset")
    public String reset(@RequestParam(defaultValue = "") String code, @RequestParam(defaultValue = "") String password,
            HttpServletRequest request, HttpServletResponse response, Model model) {
        Optional<EmailCode> waiting = waiting(request);
        if (waiting.isEmpty()) {
            return "redirect:/forgot";
        }
        String email = waiting.get().getEmail();
        // Checked first, so that a password that is refused does not use up the code.
        Optional<String> problem = passwordRules.problem(password, email);
        if (problem.isPresent()) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            model.addAttribute("passwordError", problem.get());
            model.addAttribute("code", code);
            return show(waiting.get(), model);
        }
        try {
            codes.use(waiting.get(), code);
            User user = users.changePassword(email, password).orElseThrow(EmailCodeService::wrongCode);
            connections.closeAllOf(user.getUsername());
            EmailCodeService.inBackground(() -> emails.sendPasswordChanged(user));
            codeCookie.clear(response);
            return logins.logIn(user, response);
        } catch (EmailCodeException e) {
            return refuse(e, waiting.get(), response, model);
        }
    }

    @PostMapping("/reset/resend")
    public String resend(HttpServletRequest request, HttpServletResponse response, Model model) {
        Optional<EmailCode> waiting = waiting(request);
        if (waiting.isEmpty()) {
            return "redirect:/forgot";
        }
        try {
            codes.resend(waiting.get(), request.getRemoteAddr());
            return "redirect:/reset?sent";
        } catch (EmailCodeException e) {
            return refuse(e, waiting.get(), response, model);
        }
    }

    private Optional<EmailCode> waiting(HttpServletRequest request) {
        return codeCookie.read(request).filter(code -> code.getPurpose() == Purpose.RESET);
    }

    private String refuse(EmailCodeException e, EmailCode code, HttpServletResponse response, Model model) {
        response.setStatus(e.getStatus().value());
        model.addAttribute("error", e.getMessage());
        return show(code, model);
    }

    private String show(EmailCode code, Model model) {
        model.addAttribute("email", code.getEmail());
        model.addAttribute("resendIn", codes.secondsUntilResend(code));
        return "reset";
    }
}
