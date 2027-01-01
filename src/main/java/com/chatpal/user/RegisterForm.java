package com.chatpal.user;

import com.chatpal.email.EmailAddress;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** The password and the email are checked separately, because that involves more than their spelling. */
public record RegisterForm(
        @NotBlank(message = "Enter your name")
        @Size(max = 60, message = "Use 60 characters or fewer")
        String displayName,

        String email,

        @Pattern(regexp = UserService.USERNAME, message = UserService.USERNAME_HELP)
        String username,

        String password) {

    public RegisterForm {
        displayName = displayName == null ? "" : displayName.strip();
        email = EmailAddress.normalize(email);
        username = UserService.normalize(username);
        password = password == null ? "" : password;
    }
}
