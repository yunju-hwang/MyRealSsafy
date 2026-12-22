package com.ssafy.myrealssafy.media;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class LocalImages {
    static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final java.util.regex.Pattern PUBLIC_URL = java.util.regex.Pattern.compile(
            "/api/v1/media/public/([0-9]{1,19})/([0-9a-f-]{36}\\.(?:jpg|png|gif|webp))");
    private static final long MAX_PIXELS = 24_000_000;
    private final Path root;

    LocalImages(@Value("${app.media.directory}") String directory) {
        root = Path.of(directory).toAbsolutePath().normalize();
    }

    Image save(long memberId, Visibility visibility, MultipartFile file) {
        if (file.isEmpty()) throw invalidImage();
        if (file.getSize() > MAX_BYTES) throw tooLarge();
        try {
            return save(memberId, visibility, file.getBytes());
        } catch (IOException ex) {
            throw invalidImage();
        }
    }

    Image save(long memberId, Visibility visibility, byte[] bytes) {
        Format format = inspect(bytes);
        String filename = UUID.randomUUID() + "." + format.extension;
        Path directory = directory(visibility, memberId);
        try {
            Files.createDirectories(directory);
            Path temporary = Files.createTempFile(directory, "image-", ".tmp");
            try {
                Files.write(temporary, bytes);
                Files.move(temporary, directory.resolve(filename));
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "IMAGE_STORAGE_UNAVAILABLE", "사진 저장소를 이용할 수 없습니다.");
        }
        return new Image("/api/v1/media/" + visibility.segment() + "/" + memberId + "/" + filename,
                format.type.toString(), bytes.length, visibility);
    }

    Download load(Visibility visibility, long memberId, String filename) {
        Format format = switch (filename.substring(filename.lastIndexOf('.') + 1)) {
            case "jpg" -> Format.JPEG;
            case "png" -> Format.PNG;
            case "gif" -> Format.GIF;
            case "webp" -> Format.WEBP;
            default -> throw invalidImage();
        };
        Path directory = directory(visibility, memberId);
        Path file = directory.resolve(filename).normalize();
        if (!directory.equals(file.getParent()) || !Files.isRegularFile(file, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "IMAGE_NOT_FOUND", "이미지를 찾을 수 없습니다.");
        }
        try {
            return new Download(new FileSystemResource(file), format.type, Files.size(file));
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "IMAGE_STORAGE_UNAVAILABLE", "사진 저장소를 이용할 수 없습니다.");
        }
    }

    /** 다른 회원도 볼 수 있어야 하는 프로필 사진처럼, 본인이 공개로 올린 파일의 주소인지 확인한다. */
    public boolean isOwnPublicImage(long memberId, String url) {
        var matcher = PUBLIC_URL.matcher(url);
        return matcher.matches() && matcher.group(1).equals(Long.toString(memberId))
                && Files.isRegularFile(directory(Visibility.PUBLIC, memberId).resolve(matcher.group(2)), java.nio.file.LinkOption.NOFOLLOW_LINKS);
    }

    private Path directory(Visibility visibility, long memberId) {
        return root.resolve(visibility.segment()).resolve(Long.toString(memberId));
    }

    static Format inspect(byte[] bytes) {
        if (isWebp(bytes)) {
            long pixels = webpPixels(bytes);
            if (pixels <= 0 || pixels > MAX_PIXELS) throw invalidImage();
            return Format.WEBP;
        }
        try (var content = new java.io.ByteArrayInputStream(bytes); var image = new javax.imageio.stream.MemoryCacheImageInputStream(content)) {
            var readers = ImageIO.getImageReaders(image);
            if (!readers.hasNext()) throw invalidImage();
            var reader = readers.next();
            try {
                Format format = switch (reader.getFormatName().toUpperCase(Locale.ROOT)) {
                    case "JPEG" -> Format.JPEG;
                    case "PNG" -> Format.PNG;
                    case "GIF" -> Format.GIF;
                    default -> throw invalidImage();
                };
                reader.setInput(image, true, true);
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels <= 0 || pixels > MAX_PIXELS) throw invalidImage();
                return format;
            } finally {
                reader.dispose();
            }
        } catch (IOException ex) {
            throw invalidImage();
        }
    }

    private static boolean isWebp(byte[] bytes) {
        return bytes.length >= 30 && ascii(bytes, 0).equals("RIFF") && ascii(bytes, 8).equals("WEBP");
    }

    /** JDK는 WebP를 읽지 못하므로 헤더에서 크기만 확인한다. */
    private static long webpPixels(byte[] b) {
        return switch (ascii(b, 12)) {
            case "VP8X" -> (1L + unsigned(b, 24, 3)) * (1L + unsigned(b, 27, 3));
            case "VP8L" -> b[20] != 0x2f ? 0 : (1L + (unsigned(b, 21, 4) & 0x3fff)) * (1L + (unsigned(b, 21, 4) >> 14 & 0x3fff));
            case "VP8 " -> unsigned(b, 23, 3) != 0x2a019d ? 0 : (unsigned(b, 26, 2) & 0x3fff) * (unsigned(b, 28, 2) & 0x3fff);
            default -> 0;
        };
    }

    private static String ascii(byte[] bytes, int offset) {
        return new String(bytes, offset, 4, java.nio.charset.StandardCharsets.US_ASCII);
    }

    private static long unsigned(byte[] bytes, int offset, int length) {
        long value = 0;
        for (int index = length - 1; index >= 0; index--) value = value << 8 | bytes[offset + index] & 0xff;
        return value;
    }

    static ApiException tooLarge() {
        return new ApiException(HttpStatus.CONTENT_TOO_LARGE, "IMAGE_TOO_LARGE", "사진은 5MB까지 업로드할 수 있습니다.");
    }

    private static ApiException invalidImage() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_IMAGE", "JPEG, PNG, GIF, WebP 이미지인지 확인해 주세요.");
    }

    enum Visibility {
        PUBLIC, PRIVATE;
        String segment() { return name().toLowerCase(Locale.ROOT); }
    }

    enum Format {
        JPEG("jpg", MediaType.IMAGE_JPEG), PNG("png", MediaType.IMAGE_PNG), GIF("gif", MediaType.IMAGE_GIF),
        WEBP("webp", MediaType.parseMediaType("image/webp"));
        final String extension;
        final MediaType type;
        Format(String extension, MediaType type) { this.extension = extension; this.type = type; }
    }

    record Image(String url, String contentType, long size, Visibility visibility) {}
    record Download(Resource content, MediaType type, long bytes) {}
}
