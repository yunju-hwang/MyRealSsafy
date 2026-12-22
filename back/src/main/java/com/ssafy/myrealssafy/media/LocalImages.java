package com.ssafy.myrealssafy.media;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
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
class LocalImages {
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private final Path root;

    LocalImages(@Value("${app.media.directory}") String directory) {
        root = Path.of(directory).toAbsolutePath().normalize();
    }

    Image save(long memberId, Visibility visibility, MultipartFile file) {
        if (file.isEmpty()) throw invalidImage();
        if (file.getSize() > MAX_BYTES) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "IMAGE_TOO_LARGE", "사진은 5MB까지 업로드할 수 있습니다.");
        }
        Format format = inspect(file);
        String filename = UUID.randomUUID() + "." + format.extension;
        Path directory = directory(visibility, memberId);
        try {
            Files.createDirectories(directory);
            Path temporary = Files.createTempFile(directory, "image-", ".tmp");
            try (var data = file.getInputStream()) {
                Files.copy(data, temporary, StandardCopyOption.REPLACE_EXISTING);
                Files.move(temporary, directory.resolve(filename));
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "IMAGE_STORAGE_UNAVAILABLE", "사진 저장소를 이용할 수 없습니다.");
        }
        return new Image("/api/v1/media/" + visibility.segment() + "/" + memberId + "/" + filename,
                format.type.toString(), file.getSize(), visibility);
    }

    Download load(Visibility visibility, long memberId, String filename) {
        Format format = switch (filename.substring(filename.lastIndexOf('.') + 1)) {
            case "jpg" -> Format.JPEG;
            case "png" -> Format.PNG;
            case "gif" -> Format.GIF;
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

    private Path directory(Visibility visibility, long memberId) {
        return root.resolve(visibility.segment()).resolve(Long.toString(memberId));
    }

    private static Format inspect(MultipartFile file) {
        try (var content = file.getInputStream(); var image = new javax.imageio.stream.MemoryCacheImageInputStream(content)) {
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
                if (pixels <= 0 || pixels > 24_000_000) throw invalidImage();
                return format;
            } finally {
                reader.dispose();
            }
        } catch (IOException ex) {
            throw invalidImage();
        }
    }

    private static ApiException invalidImage() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_IMAGE", "JPEG, PNG, GIF 사진 파일을 확인해 주세요.");
    }

    enum Visibility {
        PUBLIC, PRIVATE;
        String segment() { return name().toLowerCase(Locale.ROOT); }
    }

    private enum Format {
        JPEG("jpg", MediaType.IMAGE_JPEG), PNG("png", MediaType.IMAGE_PNG), GIF("gif", MediaType.IMAGE_GIF);
        final String extension;
        final MediaType type;
        Format(String extension, MediaType type) { this.extension = extension; this.type = type; }
    }

    record Image(String url, String contentType, long size, Visibility visibility) {}
    record Download(Resource content, MediaType type, long bytes) {}
}
