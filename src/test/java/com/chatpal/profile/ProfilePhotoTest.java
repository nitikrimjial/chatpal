package com.chatpal.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chatpal.ApiTest;
import com.chatpal.user.User;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class ProfilePhotoTest extends ApiTest {

    private User asha;
    private User ravi;

    @BeforeEach
    void createPeople() {
        asha = user("photo_asha", "Asha K");
        ravi = user("photo_ravi", "Ravi S");
    }

    @Test
    void isMissingAtFirst() throws Exception {
        photoOf(asha, ravi).andExpect(status().isNotFound());
        versionShownTo(ravi, 0);
    }

    @Test
    void isShownToOthersAsASmallSquare() throws Exception {
        upload(asha, jpeg(picture(400, 300, Color.RED))).andExpect(status().isOk()).andExpect(jsonPath("$.photoVersion").value(1));

        byte[] shown = photoOf(asha, ravi).andExpect(status().isOk()).andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andReturn().getResponse().getContentAsByteArray();

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(shown));
        assertThat(image.getWidth()).isEqualTo(256);
        assertThat(image.getHeight()).isEqualTo(256);
        Color middle = new Color(image.getRGB(128, 128));
        assertThat(middle.getRed()).isGreaterThan(240);
        assertThat(middle.getBlue()).isLessThan(20);
    }

    /** Cameras write the place a photo was taken into the file. */
    @Test
    void dropsEverythingButThePicture() throws Exception {
        upload(asha, withComment(jpeg(picture(256, 256, Color.RED)), "GPS 12.9716 77.5946")).andExpect(status().isOk());

        byte[] shown = photoOf(asha, ravi).andReturn().getResponse().getContentAsByteArray();

        assertThat(new String(shown, StandardCharsets.ISO_8859_1)).doesNotContain("GPS");
    }

    @Test
    void isKeptByBrowsersUntilItChanges() throws Exception {
        upload(asha, jpeg(picture(256, 256, Color.RED)));

        assertThat(photoOf(asha, ravi).andReturn().getResponse().getHeaders("Cache-Control"))
                .containsExactly("max-age=31536000, private, immutable");
    }

    /** A browser that still has an old photo must not take it for the new one. */
    @Test
    void neverUsesAVersionTwice() throws Exception {
        upload(asha, jpeg(picture(256, 256, Color.RED))).andExpect(jsonPath("$.photoVersion").value(1));
        as(asha, delete("/api/me/photo")).andExpect(status().isOk()).andExpect(jsonPath("$.photoVersion").value(0));
        photoOf(asha, ravi).andExpect(status().isNotFound());
        as(asha, delete("/api/me/photo")).andExpect(status().isOk());

        upload(asha, jpeg(picture(256, 256, Color.BLUE))).andExpect(jsonPath("$.photoVersion").value(2));
        versionShownTo(ravi, 2);
    }

    @Test
    void comesWithSearchResultsAndChats() throws Exception {
        upload(asha, jpeg(picture(256, 256, Color.RED)));

        as(ravi, get("/api/users").param("q", "photo_asha")).andExpect(jsonPath("$[*].photoVersion", contains(1)));
        as(ravi, post("/api/conversations/private"), "{\"userId\": " + asha.getId() + "}")
                .andExpect(jsonPath("$.members[*].photoVersion", containsInAnyOrder(0, 1)));
    }

    @Test
    void canBeVeryDetailed() throws Exception {
        BufferedImage noise = new BufferedImage(256, 256, BufferedImage.TYPE_INT_RGB);
        Random random = new Random(1);
        for (int i = 0; i < 256 * 256; i++) {
            noise.setRGB(i % 256, i / 256, random.nextInt(0x1000000));
        }

        upload(asha, jpeg(noise)).andExpect(status().isOk());
    }

    @Test
    void refusesFilesThatAreNotSmallPictures() throws Exception {
        byte[] good = jpeg(picture(256, 256, Color.RED));
        for (byte[] bad : new byte[][] {new byte[0], "<svg onload='alert(1)'/>".getBytes(StandardCharsets.UTF_8),
                Arrays.copyOf(good, 40), jpeg(picture(513, 10, Color.RED)), Arrays.copyOf(good, 200 * 1024 + 1)}) {
            upload(asha, bad).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value("This picture can't be used. Try another one."));
        }
        versionShownTo(ravi, 0);
    }

    @Test
    void canOnlyBeChangedTenTimesAnHour() throws Exception {
        byte[] photo = jpeg(picture(20, 20, Color.RED));
        for (int i = 0; i < 10; i++) {
            upload(asha, photo).andExpect(status().isOk());
        }

        upload(asha, photo).andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.detail").isNotEmpty());
        upload(ravi, photo).andExpect(status().isOk());
    }

    private ResultActions photoOf(User person, User viewer) throws Exception {
        return as(viewer, get("/api/users/" + person.getId() + "/photo").param("v", "1"));
    }

    private void versionShownTo(User viewer, int version) throws Exception {
        as(viewer, get("/api/users/" + asha.getId() + "/profile")).andExpect(jsonPath("$.photoVersion").value(version));
    }

    private ResultActions upload(User user, byte[] file) throws Exception {
        return as(user, put("/api/me/photo").contentType(MediaType.IMAGE_JPEG).content(file));
    }

    private static BufferedImage picture(int width, int height, Color color) {
        BufferedImage picture = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < width * height; i++) {
            picture.setRGB(i % width, i / width, color.getRGB());
        }
        return picture;
    }

    private static byte[] jpeg(BufferedImage picture) throws IOException {
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        ImageIO.write(picture, "jpeg", file);
        return file.toByteArray();
    }

    /** Puts a comment right after the two bytes every JPEG file starts with. */
    private static byte[] withComment(byte[] jpeg, String comment) {
        byte[] text = comment.getBytes(StandardCharsets.US_ASCII);
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        file.write(jpeg, 0, 2);
        file.writeBytes(new byte[] {(byte) 0xFF, (byte) 0xFE, 0, (byte) (text.length + 2)});
        file.writeBytes(text);
        file.write(jpeg, 2, jpeg.length - 2);
        return file.toByteArray();
    }
}
