package com.chatpal.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Says what ChatPal keeps about people. Questions go to the address that ChatPal's emails come from. */
@Controller
public class PrivacyController {

    private final String contact;

    public PrivacyController(@Value("${chatpal.mail.from}") String contact) {
        this.contact = contact;
    }

    @GetMapping("/privacy")
    public String privacy(Model model) {
        model.addAttribute("contact", contact);
        return "privacy";
    }
}
