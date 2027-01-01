package com.chatpal.user;

import com.chatpal.email.Mailer;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/** The emails about accounts. */
@Component
class AccountEmails {

    private final Mailer mailer;

    AccountEmails(Mailer mailer) {
        this.mailer = mailer;
    }

    void sendConfirmationCode(String email, String code) {
        mailer.send(email, code + " is your ChatPal code", page("Confirm your email",
                "<p>Enter this code in ChatPal to confirm that this is your address:</p>" + large(code)
                        + "<p>It works for 10 minutes. If you didn't ask for it, you can ignore this email.</p>"));
    }

    void sendResetCode(User user, String code) {
        mailer.send(user.getEmail(), code + " is your ChatPal code", page("Choose a new password",
                greeting(user) + "<p>Enter this code in ChatPal to choose a new password:</p>" + large(code)
                        + "<p>It works for 10 minutes. Never share it: ChatPal will not ask you for it. "
                        + "If you didn't ask for it, your password is still safe and you can ignore this email.</p>"));
    }

    void sendAlreadyRegistered(User user) {
        mailer.send(user.getEmail(), "You already have a ChatPal account", page("You already have an account",
                greeting(user) + "<p>Someone, probably you, just tried to use this address for a ChatPal account. You already have "
                        + "one, with the username <strong>" + HtmlUtils.htmlEscape(user.getUsername()) + "</strong>.</p>"
                        + "<p>Log in with it, or choose \"Forgot password?\" on the login page if you don't remember the password. "
                        + "If this wasn't you, there is nothing you need to do.</p>"));
    }

    void sendPasswordChanged(User user) {
        mailer.send(user.getEmail(), "Your ChatPal password was changed", page("Your password was changed",
                greeting(user) + "<p>Your ChatPal password was just changed, and every other device was logged out.</p>"
                        + "<p>If this wasn't you, choose \"Forgot password?\" on the login page right away to take your account "
                        + "back.</p>"));
    }

    private static String greeting(User user) {
        return "<p>Hi " + HtmlUtils.htmlEscape(user.getDisplayName()) + ",</p>";
    }

    private static String large(String code) {
        return "<p style=\"margin:24px 0;font-size:34px;font-weight:bold;letter-spacing:6px\">" + code + "</p>";
    }

    /** Mail programs understand little CSS, and only inside the tags. */
    private static String page(String title, String body) {
        return "<!DOCTYPE html><html lang=\"en\"><body style=\"margin:0;padding:24px;background:#d6e8f4\">"
                + "<div style=\"max-width:480px;margin:0 auto;padding:28px 32px;background:#ffffff;border-radius:16px;"
                + "font-family:'Segoe UI',Arial,sans-serif;font-size:16px;line-height:1.5;color:#17324d\">"
                + "<p style=\"margin:0 0 20px;font-size:20px;font-weight:bold\">ChatPal</p>"
                + "<h1 style=\"margin:0 0 12px;font-size:22px\">" + title + "</h1>" + body + "</div></body></html>";
    }
}
