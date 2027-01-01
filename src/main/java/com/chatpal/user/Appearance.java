package com.chatpal.user;

import com.chatpal.common.Theme;
import jakarta.validation.constraints.NotNull;

/** How the whole app looks for someone. Only they see it. */
public record Appearance(
        @NotNull(message = "Choose a brightness") Brightness brightness,
        @NotNull(message = "Choose a theme") Theme theme) {
}
