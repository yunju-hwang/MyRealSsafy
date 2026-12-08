package com.ssafy.myrealssafy.attraction.controller;

import com.ssafy.myrealssafy.attraction.service.AttractionCatalogService;
import com.ssafy.myrealssafy.attraction.service.AttractionCatalogService.AttractionPage;
import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class BookmarkController {
    private final AttractionCatalogService catalog;

    public BookmarkController(AttractionCatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/bookmarks")
    public ResponseEntity<ApiResponse<AttractionPage>> bookmarks(
            @AuthenticationPrincipal AccessSession session,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "sort", defaultValue = "createdAt,desc") String sort) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("찜 목록 조회 완료", catalog.bookmarks(session.memberId(), page, size, sort)));
    }

    @PostMapping("/attractions/{attractionId}/bookmark")
    public ResponseEntity<ApiResponse<BookmarkStatus>> addBookmark(@AuthenticationPrincipal AccessSession session,
            @PathVariable("attractionId") @Positive long attractionId) {
        catalog.addBookmark(session.memberId(), attractionId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("관광지 찜 등록 완료", new BookmarkStatus(attractionId, true)));
    }

    @DeleteMapping("/attractions/{attractionId}/bookmark")
    public ResponseEntity<Void> removeBookmark(@AuthenticationPrincipal AccessSession session,
            @PathVariable("attractionId") @Positive long attractionId) {
        catalog.removeBookmark(session.memberId(), attractionId);
        return ResponseEntity.noContent().build();
    }

    public record BookmarkStatus(long attractionId, boolean bookmarked) {}
}
