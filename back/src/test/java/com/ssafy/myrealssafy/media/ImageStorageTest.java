package com.ssafy.myrealssafy.media;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.media.LocalImages.Visibility;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.InetAddress;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ImageStorageTest {
    // 1x1 무손실 WebP
    private static final byte[] WEBP = Base64.getDecoder().decode("UklGRhoAAABXRUJQVlA4TA0AAAAvAAAAEAcQERGIiP4HAA==");
    @TempDir
    Path directory;

    @Test
    void storesPastedImagesAndServesThemBack() throws Exception {
        var images = new LocalImages(directory.toString());
        byte[] png = png();
        var pasted = images.save(7, Visibility.PUBLIC, new RemoteImages().fetch("data:image/png;base64," + Base64.getEncoder().encodeToString(png)));
        assertTrue(pasted.url().endsWith(".png"));
        String name = pasted.url().substring(pasted.url().lastIndexOf('/') + 1);
        assertArrayEquals(png, images.load(Visibility.PUBLIC, 7, name).content().getInputStream().readAllBytes());
        var webp = images.save(7, Visibility.PRIVATE, WEBP);
        assertEquals("image/webp", webp.contentType());
        assertTrue(webp.url().endsWith(".webp"));
    }

    @Test
    void onlyOwnExistingPublicImageCanBeProfile() throws Exception {
        var images = new LocalImages(directory.toString());
        String open = images.save(7, Visibility.PUBLIC, png()).url();
        String hidden = images.save(7, Visibility.PRIVATE, png()).url();
        assertTrue(images.isOwnPublicImage(7, open));
        assertFalse(images.isOwnPublicImage(8, open));
        assertFalse(images.isOwnPublicImage(7, hidden));
        assertFalse(images.isOwnPublicImage(7, open.replaceAll("[0-9a-f-]{36}", "00000000-0000-0000-0000-000000000000")));
        assertFalse(images.isOwnPublicImage(7, "/api/v1/media/public/7/../../private/7/a.png"));
    }

    @Test
    void rejectsContentThatIsNotAnImage() {
        assertThrows(ApiException.class, () -> LocalImages.inspect("<html><img src=x></html>".getBytes()));
        assertThrows(ApiException.class, () -> LocalImages.inspect("<svg onload='alert(1)'/>".getBytes()));
        assertThrows(ApiException.class, () -> LocalImages.inspect(new byte[0]));
    }

    @Test
    void allowsOnlyPublicAddresses() throws Exception {
        for (String blocked : List.of("127.0.0.1", "10.0.0.1", "172.16.0.1", "192.168.0.1", "169.254.169.254", "100.64.0.1", "0.0.0.0",
                "224.0.0.1", "255.255.255.255", "::1", "::ffff:127.0.0.1", "fe80::1", "fc00::1", "64:ff9b::7f00:1", "2002:7f00:1::", "2001:db8::1")) {
            assertFalse(RemoteImages.isPublic(InetAddress.getByName(blocked)), blocked);
        }
        for (String allowed : List.of("8.8.8.8", "203.0.114.1", "2606:4700:4700::1111")) {
            assertTrue(RemoteImages.isPublic(InetAddress.getByName(allowed)), allowed);
        }
    }

    private static byte[] png() throws Exception {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", out);
        return out.toByteArray();
    }
}
