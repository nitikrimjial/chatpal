package com.chatpal.profile;

import com.chatpal.user.ProfileLink;
import com.chatpal.user.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** What people can change about their own profile. */
public record ProfileForm(
        @NotBlank(message = "Enter your name") @Size(max = 60, message = TOO_LONG) String displayName,
        @Size(max = User.MAX_ABOUT, message = TOO_LONG) String about,
        @Size(max = 5, message = "Add at most {max} links") List<@NotNull @Valid Link> links) {

    private static final String TOO_LONG = "Use {max} characters or fewer";

    public record Link(
            @NotBlank(message = "Give each link a name") @Size(max = ProfileLink.MAX_LABEL, message = TOO_LONG) String label,
            String address) {

        public Link {
            label = label == null ? "" : label.strip();
            address = address == null ? "" : address.strip();
        }

        @AssertTrue(message = "Enter a web address that starts with https://")
        boolean isWebsite() {
            return ProfileLink.isWebsite(address);
        }
    }

    public ProfileForm {
        displayName = displayName == null ? "" : displayName.strip();
        about = about == null ? "" : about.strip().replace("\r\n", "\n");
        links = links == null ? List.of() : links;
    }

    List<ProfileLink> profileLinks() {
        return links.stream().map(link -> new ProfileLink(link.label(), link.address())).toList();
    }
}
