package com.chatpal.user;

import com.chatpal.email.EmailAddress;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

/** The last step for someone new who comes from Google: how friends will see and find them. */
@Controller
public class GoogleSignUpController {

    private static final int MAX_NAME = 60;
    private static final int MAX_USERNAME = 30;

    private final UserService users;
    private final LoginStarter logins;
    private final GoogleSignUps signUps;

    GoogleSignUpController(UserService users, LoginStarter logins, GoogleSignUps signUps) {
        this.users = users;
        this.logins = logins;
        this.signUps = signUps;
    }

    @GetMapping("/register/google")
    public String page(HttpServletRequest request, Model model) {
        Optional<GooglePerson> person = signUps.find(request);
        if (person.isEmpty()) {
            return "redirect:/login";
        }
        String name = person.get().name();
        model.addAttribute("form", new GoogleSignUpForm(name.length() > MAX_NAME ? "" : name, suggestion(person.get().email())));
        model.addAttribute("email", person.get().email());
        return "register-google";
    }

    @PostMapping("/register/google")
    public String finish(@Valid @ModelAttribute("form") GoogleSignUpForm form, BindingResult result,
            HttpServletRequest request, HttpServletResponse response, Model model) {
        Optional<GooglePerson> person = signUps.find(request);
        if (person.isEmpty()) {
            return "redirect:/login";
        }
        if (!result.hasErrors()) {
            try {
                User user = users.registerWithGoogle(person.get(), form.username(), form.displayName());
                signUps.finish(request, response);
                return logins.logIn(user, response);
            } catch (UsernameTakenException e) {
                result.rejectValue("username", "taken", AuthController.taken(form.username()));
            } catch (EmailCodeException e) {
                // The address or the Google account got an account of its own in the meantime.
                signUps.finish(request, response);
                return "redirect:/login?google=failed";
            }
        }
        response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
        model.addAttribute("errors", AuthController.messagesByField(result));
        model.addAttribute("email", person.get().email());
        return "register-google";
    }

    /** Based on the address, or nothing if that is not a free username. */
    private String suggestion(String email) {
        String name = EmailAddress.name(email).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
        String username = name.substring(0, Math.min(name.length(), MAX_USERNAME));
        return username.matches(UserService.USERNAME) && !users.isTaken(username) ? username : "";
    }
}
