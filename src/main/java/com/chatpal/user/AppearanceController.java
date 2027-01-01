package com.chatpal.user;

import com.chatpal.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AppearanceController {

    private final AppearanceService appearances;

    public AppearanceController(AppearanceService appearances) {
        this.appearances = appearances;
    }

    @PutMapping("/api/me/appearance")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void change(@AuthenticationPrincipal CurrentUser current, @Valid @RequestBody Appearance appearance) {
        appearances.change(current.id(), appearance);
    }
}
