package com.chatpal.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterForm(
        @NotBlank(message = "Enter your name")
        @Size(max = 60, message = "Use 60 characters or fewer")
        String displayName,

        @Pattern(regexp = UserService.USERNAME, message = "Use 3 to 30 letters, numbers or underscores")
        String username,

        @ValidPassword
        String password) {

    public RegisterForm {
        displayName = displayName == null ? "" : displayName.strip();
        username = UserService.normalize(username);
        password = password == null ? "" : password;
    }
}
