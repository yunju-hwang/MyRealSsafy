package com.ssafy.myrealssafy.inventory;

import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/inventory/objects")
class InventoryController {
    private final InventoryService inventory;

    InventoryController(InventoryService inventory) {
        this.inventory = inventory;
    }

    @GetMapping
    ApiResponse<InventoryService.Page> list(@AuthenticationPrincipal AccessSession session,
            @RequestParam(name = "placed", required = false) Boolean placed,
            @RequestParam(name = "category", required = false) @Size(max = 30) String category,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "sort", defaultValue = "acquiredAt,desc") String sort) {
        return ApiResponse.success("인벤토리 조회 완료", inventory.list(session.memberId(), placed, category, page, size, sort));
    }
}
