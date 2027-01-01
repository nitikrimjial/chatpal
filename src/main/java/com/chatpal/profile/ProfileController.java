package com.chatpal.profile;

import com.chatpal.common.ApiException;
import com.chatpal.security.CurrentUser;
import jakarta.validation.Valid;
import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ProfileController {

    /** Pages ask for a photo with its version in the address, so what a browser keeps never goes out of date. */
    private static final CacheControl KEEP = CacheControl.maxAge(Duration.ofDays(365)).cachePrivate().immutable();

    private final ProfileService profiles;

    public ProfileController(ProfileService profiles) {
        this.profiles = profiles;
    }

    @GetMapping("/api/users/{id}/profile")
    public ProfileView profile(@AuthenticationPrincipal CurrentUser current, @PathVariable long id) {
        return profiles.find(current.id(), id);
    }

    @GetMapping("/api/users/{id}/photo")
    public ResponseEntity<byte[]> photo(@AuthenticationPrincipal CurrentUser current, @PathVariable long id) {
        byte[] image = profiles.photo(current.id(), id).orElseThrow(() -> ApiException.notFound("There is no photo."));
        return ResponseEntity.ok().cacheControl(KEEP).contentType(MediaType.IMAGE_JPEG).body(image);
    }

    @PutMapping("/api/me/profile")
    public ProfileView change(@AuthenticationPrincipal CurrentUser current, @Valid @RequestBody ProfileForm form) {
        return profiles.change(current.id(), form);
    }

    @PutMapping(path = "/api/me/photo", consumes = MediaType.IMAGE_JPEG_VALUE)
    public ProfileView changePhoto(@AuthenticationPrincipal CurrentUser current, InputStream upload) throws IOException {
        profiles.countPhotoChange(current.id());
        return profiles.changePhoto(current.id(), PhotoFile.shrink(upload));
    }

    @DeleteMapping("/api/me/photo")
    public ProfileView removePhoto(@AuthenticationPrincipal CurrentUser current) {
        return profiles.removePhoto(current.id());
    }
}
