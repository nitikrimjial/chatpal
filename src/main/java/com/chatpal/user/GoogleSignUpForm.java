package com.chatpal.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record GoogleSignUpForm(
        @NotBlank(message = "Enter your name")
        @Size(max = 60, message = "Use 60 characters or fewer")
        String displayName,

        @Pattern(regexp = UserService.USERNAME, message = UserService.USERNAME_HELP)
        String username) {

    public GoogleSignUpForm {
        displayName = displayName == null ? "" : displayName.strip();
        username = UserService.normalize(username);
    }
}
