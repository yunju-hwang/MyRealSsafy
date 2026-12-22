package com.ssafy.myrealssafy.media;

import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/media")
class MediaController {
    private static final String FILE_NAME = "[0-9a-f-]{36}\\.(jpg|png|gif|webp)";
    private final LocalImages images;
    private final RemoteImages remote;

    MediaController(LocalImages images, RemoteImages remote) {
        this.images = images;
        this.remote = remote;
    }

    @PostMapping(path = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<ApiResponse<LocalImages.Image>> upload(@AuthenticationPrincipal AccessSession session,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "visibility", defaultValue = "PRIVATE") LocalImages.Visibility visibility) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("이미지를 저장했습니다.", images.save(session.memberId(), visibility, file)));
    }

    /** 웹에서 복사한 이미지 주소나 data URL을 받아 업로드한 파일과 똑같이 저장한다. */
    @PostMapping(path = "/images/from-url", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<ApiResponse<LocalImages.Image>> importFromUrl(@AuthenticationPrincipal AccessSession session,
            @Valid @RequestBody UrlRequest request) {
        var visibility = request.visibility() == null ? LocalImages.Visibility.PRIVATE : request.visibility();
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("이미지를 저장했습니다.", images.save(session.memberId(), visibility, remote.fetch(request.url()))));
    }

    // 5MB 이미지를 base64로 바꾼 길이까지 받는다.
    record UrlRequest(@NotBlank @Size(max = 7_200_000) String url, LocalImages.Visibility visibility) {}

    @GetMapping("/public/{owner}/{file}")
    ResponseEntity<Resource> publicImage(@PathVariable("owner") @Positive long owner,
            @PathVariable("file") @Pattern(regexp = FILE_NAME) String file) {
        return download(LocalImages.Visibility.PUBLIC, owner, file);
    }

    @GetMapping("/private/{owner}/{file}")
    ResponseEntity<Resource> privateImage(@AuthenticationPrincipal AccessSession session,
            @PathVariable("owner") @Positive long owner, @PathVariable("file") @Pattern(regexp = FILE_NAME) String file) {
        if (session.memberId() != owner) throw new ApiException(HttpStatus.NOT_FOUND, "IMAGE_NOT_FOUND", "이미지를 찾을 수 없습니다.");
        return download(LocalImages.Visibility.PRIVATE, owner, file);
    }

    private ResponseEntity<Resource> download(LocalImages.Visibility visibility, long owner, String file) {
        var image = images.load(visibility, owner, file);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-Content-Type-Options", "nosniff")
                .contentType(image.type()).contentLength(image.bytes()).body(image.content());
    }
}
