package com.chatpal.user;

import com.chatpal.email.EmailAddress;
import com.chatpal.email.MailDomains;
import com.chatpal.security.CurrentUser;
import com.chatpal.user.EmailCode.Purpose;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Confirms that an email address belongs to the person who entered it, for new accounts and for older ones without one. */
@Controller
public class VerifyController {

    private final UserService users;
    private final UserRepository accounts;
    private final LoginStarter logins;
    private final EmailCodeService codes;
    private final CodeCookie codeCookie;
    private final MailDomains domains;

    VerifyController(UserService users, UserRepository accounts, LoginStarter logins, EmailCodeService codes,
            CodeCookie codeCookie, MailDomains domains) {
        this.users = users;
        this.accounts = accounts;
        this.logins = logins;
        this.codes = codes;
        this.codeCookie = codeCookie;
        this.domains = domains;
    }

    @GetMapping("/verify")
    public String codePage(@AuthenticationPrincipal CurrentUser user, HttpServletRequest request, Model model) {
        return waiting(request, user).map(code -> show(code, model)).orElse("redirect:/register");
    }

    @PostMapping("/verify")
    public String verify(@RequestParam(defaultValue = "") String code, @AuthenticationPrincipal CurrentUser user,
            HttpServletRequest request, HttpServletResponse response, Model model) {
        Optional<EmailCode> waiting = waiting(request, user);
        if (waiting.isEmpty()) {
            return "redirect:/register";
        }
        EmailCode found = waiting.get();
        try {
            codes.use(found, code);
            codeCookie.clear(response);
            if (found.getPurpose() == Purpose.ADD_EMAIL) {
                users.addEmail(found.getUserId(), found.getEmail());
                return "redirect:/";
            }
            return logins.logIn(users.register(found), response);
        } catch (EmailCodeException e) {
            return refuse(e, found, response, model);
        } catch (UsernameTakenException e) {
            RegisterForm form = new RegisterForm(found.getDisplayName(), found.getEmail(), found.getUsername(), "");
            BindingResult result = new BeanPropertyBindingResult(form, "form");
            result.rejectValue("username", "taken", AuthController.taken(form.username()));
            model.addAttribute("form", form);
            model.addAttribute(BindingResult.MODEL_KEY_PREFIX + "form", result);
            return AuthController.registerAgain(HttpStatus.UNPROCESSABLE_CONTENT, result, response, model);
        }
    }

    @PostMapping("/verify/resend")
    public String resend(@AuthenticationPrincipal CurrentUser user, HttpServletRequest request, HttpServletResponse response,
            Model model) {
        Optional<EmailCode> waiting = waiting(request, user);
        if (waiting.isEmpty()) {
            return "redirect:/register";
        }
        try {
            codes.resend(waiting.get(), request.getRemoteAddr());
            return "redirect:/verify?sent";
        } catch (EmailCodeException e) {
            return refuse(e, waiting.get(), response, model);
        }
    }

    @GetMapping("/add-email")
    public String addEmailPage(@AuthenticationPrincipal CurrentUser user) {
        return needsEmail(user) ? "add-email" : "redirect:/";
    }

    @PostMapping("/add-email")
    public String addEmail(@RequestParam(defaultValue = "") String email, @RequestParam(defaultValue = "") String password,
            @AuthenticationPrincipal CurrentUser user, HttpServletRequest request, HttpServletResponse response, Model model) {
        if (!needsEmail(user)) {
            return "redirect:/";
        }
        String address = EmailAddress.normalize(email);
        HttpStatus status = HttpStatus.UNPROCESSABLE_CONTENT;
        Optional<String> problem = AuthController.emailProblem(address, domains);
        try {
            if (problem.isPresent()) {
                model.addAttribute("emailError", problem.get());
            } else if (logins.check(user.username(), password, request).isEmpty()) {
                model.addAttribute("passwordError", "That password isn't right. Try again");
            } else {
                codeCookie.set(response, codes.start(EmailCode.toAddEmail(address, user.id()), request.getRemoteAddr()));
                return "redirect:/verify";
            }
        } catch (LoginStarter.TooManyGuesses e) {
            status = HttpStatus.TOO_MANY_REQUESTS;
            model.addAttribute("error", AuthController.TOO_MANY_GUESSES);
        } catch (EmailCodeException e) {
            status = e.getStatus();
            model.addAttribute("error", e.getMessage());
        }
        response.setStatus(status.value());
        model.addAttribute("email", address);
        return "add-email";
    }

    private boolean needsEmail(CurrentUser user) {
        return accounts.findById(user.id()).filter(found -> found.getEmail() == null).isPresent();
    }

    /** An address can only be added by the person who is logged in to that account. */
    private Optional<EmailCode> waiting(HttpServletRequest request, CurrentUser user) {
        return codeCookie.read(request).filter(code -> switch (code.getPurpose()) {
            case REGISTER -> true;
            case ADD_EMAIL -> user != null && user.id() == code.getUserId();
            case RESET -> false;
        });
    }

    private String refuse(EmailCodeException e, EmailCode code, HttpServletResponse response, Model model) {
        response.setStatus(e.getStatus().value());
        model.addAttribute("error", e.getMessage());
        return show(code, model);
    }

    private String show(EmailCode code, Model model) {
        model.addAttribute("email", code.getEmail());
        model.addAttribute("resendIn", codes.secondsUntilResend(code));
        model.addAttribute("startAgain", code.getPurpose() == Purpose.REGISTER ? "/register" : "/add-email");
        return "verify";
    }
}
