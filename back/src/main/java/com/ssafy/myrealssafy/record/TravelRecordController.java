package com.ssafy.myrealssafy.record;

import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import com.ssafy.myrealssafy.record.TravelRecordService.Visibility;
import com.ssafy.myrealssafy.record.TravelRecordService.ContentFormat;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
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
class TravelRecordController {
    private final TravelRecordService records;

    private final TravelRecordDraftService drafts;

    TravelRecordController(TravelRecordService records, TravelRecordDraftService drafts) {
        this.records = records;
        this.drafts = drafts;
    }

    @PostMapping("/visits/{visitId}/records/draft")
    ApiResponse<TravelRecordDraftService.Draft> draft(@AuthenticationPrincipal AccessSession session,
            @PathVariable("visitId") @Positive long visitId, @Valid @RequestBody DraftRequest request) {
        return ApiResponse.success("여행 일기 초안 생성 완료", drafts.generate(session.memberId(), visitId, request.memo()));
    }

    record DraftRequest(@NotBlank @Size(max = 2000) String memo) {}

    @PostMapping("/visits/{visitId}/records")
    @ResponseStatus(HttpStatus.CREATED)
    ApiResponse<TravelRecordService.Detail> create(@AuthenticationPrincipal AccessSession session,
            @PathVariable("visitId") @Positive long visitId, @Valid @RequestBody Create request) {
        return ApiResponse.success("여행 일기 작성 완료",
                records.create(session.memberId(), visitId, request.title(), request.content(), request.visibility(), request.contentFormat()));
    }

    @PostMapping("/records")
    @ResponseStatus(HttpStatus.CREATED)
    ApiResponse<TravelRecordService.Detail> create(@AuthenticationPrincipal AccessSession session,
            @Valid @RequestBody Create request) {
        return ApiResponse.success("여행 일기 작성 완료",
                records.create(session.memberId(), request.visitId(), request.title(), request.content(), request.visibility(), request.contentFormat()));
    }

    @GetMapping("/records")
    ApiResponse<TravelRecordService.Page> list(@AuthenticationPrincipal AccessSession session,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "sort", defaultValue = "createdAt,desc") String sort) {
        return ApiResponse.success("여행 일기 목록 조회 완료", records.list(session.memberId(), page, size, sort));
    }

    @GetMapping("/records/{recordId}")
    ApiResponse<TravelRecordService.Detail> detail(@AuthenticationPrincipal AccessSession session,
            @PathVariable("recordId") @Positive long recordId) {
        return ApiResponse.success("여행 일기 조회 완료", records.get(session == null ? null : session.memberId(), recordId));
    }

    @PatchMapping("/records/{recordId}")
    ApiResponse<TravelRecordService.Detail> update(@AuthenticationPrincipal AccessSession session,
            @PathVariable("recordId") @Positive long recordId, @Valid @RequestBody Patch request) {
        return ApiResponse.success("여행 일기 수정 완료",
                records.update(session.memberId(), recordId, request.title(), request.content(), request.visibility(), request.contentFormat()));
    }

    @DeleteMapping("/records/{recordId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal AccessSession session, @PathVariable("recordId") @Positive long recordId) {
        records.delete(session.memberId(), recordId);
    }

    @PostMapping("/records/{recordId}/photos")
    @ResponseStatus(HttpStatus.CREATED)
    ApiResponse<TravelRecordMapper.Photo> addPhoto(@AuthenticationPrincipal AccessSession session,
            @PathVariable("recordId") @Positive long recordId, @Valid @RequestBody PhotoRequest request) {
        return ApiResponse.success("여행 사진 등록 완료", records.addPhoto(session.memberId(), recordId, request.imageUrl(),
                request.displayOrder() == null ? 0 : request.displayOrder()));
    }

    @DeleteMapping("/records/{recordId}/photos/{photoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removePhoto(@AuthenticationPrincipal AccessSession session, @PathVariable("recordId") @Positive long recordId,
            @PathVariable("photoId") @Positive long photoId) {
        records.removePhoto(session.memberId(), recordId, photoId);
    }

    record Create(@NotBlank @Size(max = 150) String title, @NotBlank @Size(max = 10000) String content,
                  Visibility visibility, @Positive Long visitId, ContentFormat contentFormat) {}
    record Patch(@Size(max = 150) String title, @Size(max = 10000) String content, Visibility visibility, ContentFormat contentFormat) {}
    record PhotoRequest(@NotBlank @Size(max = 500) String imageUrl, @PositiveOrZero Integer displayOrder) {}
}
