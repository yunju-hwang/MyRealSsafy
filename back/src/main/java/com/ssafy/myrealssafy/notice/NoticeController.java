package com.ssafy.myrealssafy.notice;

import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
class NoticeController {
    private final NoticeService notices;

    NoticeController(NoticeService notices) { this.notices = notices; }

    @GetMapping("/notices")
    ApiResponse<NoticeService.Page> list(@RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "sort", defaultValue = "createdAt,desc") String sort) {
        return ApiResponse.success("공지사항 목록 조회 완료", notices.list(page, size, sort));
    }

    @GetMapping("/notices/{noticeId}")
    ApiResponse<NoticeMapper.Detail> detail(@PathVariable("noticeId") @Positive long id) {
        return ApiResponse.success("공지사항 조회 완료", notices.read(id));
    }

    @PostMapping("/admin/notices")
    @ResponseStatus(HttpStatus.CREATED)
    ApiResponse<NoticeMapper.Detail> create(@AuthenticationPrincipal AccessSession session, @Valid @RequestBody Create request) {
        return ApiResponse.success("공지사항 등록 완료", notices.create(session.memberId(), request));
    }

    @PatchMapping("/admin/notices/{noticeId}")
    ApiResponse<NoticeMapper.Detail> update(@PathVariable("noticeId") @Positive long id, @Valid @RequestBody Patch request) {
        return ApiResponse.success("공지사항 수정 완료", notices.update(id, request));
    }

    @DeleteMapping("/admin/notices/{noticeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable("noticeId") @Positive long id) { notices.delete(id); }

    record Create(@NotBlank @Size(max = 200) String title, @NotBlank @Size(max = 10000) String content, Boolean isPinned) {}
    record Patch(@Size(max = 200) String title, @Size(max = 10000) String content, Boolean isPinned) {}
}
