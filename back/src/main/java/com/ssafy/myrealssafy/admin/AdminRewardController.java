package com.ssafy.myrealssafy.admin;

import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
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
@RequestMapping("/api/v1/admin")
class AdminRewardController {
    private final AdminRewardService rewards;

    AdminRewardController(AdminRewardService rewards) { this.rewards = rewards; }

    @GetMapping("/objects")
    ApiResponse<AdminRewardService.Page<AdminRewardMapper.ObjectRow>> objects(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "sort", defaultValue = "createdAt,desc") String sort) {
        return ApiResponse.success("오브젝트 목록 조회 완료", rewards.objects(page, size, sort));
    }

    @PostMapping("/objects")
    @ResponseStatus(HttpStatus.CREATED)
    ApiResponse<AdminRewardMapper.ObjectRow> createObject(@Valid @RequestBody ObjectRequest request) {
        return ApiResponse.success("오브젝트 등록 완료", rewards.createObject(request));
    }

    @PatchMapping("/objects/{objectId}")
    ApiResponse<AdminRewardMapper.ObjectRow> updateObject(@PathVariable("objectId") @Positive long id,
            @Valid @RequestBody ObjectRequest request) {
        return ApiResponse.success("오브젝트 수정 완료", rewards.updateObject(id, request));
    }

    @GetMapping("/reward-rules")
    ApiResponse<AdminRewardService.Page<AdminRewardMapper.RuleRow>> rules(
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "sort", defaultValue = "createdAt,desc") String sort) {
        return ApiResponse.success("보상 규칙 목록 조회 완료", rewards.rules(page, size, sort));
    }

    @PostMapping("/reward-rules")
    @ResponseStatus(HttpStatus.CREATED)
    ApiResponse<AdminRewardMapper.RuleRow> createRule(@Valid @RequestBody RuleRequest request) {
        return ApiResponse.success("보상 규칙 등록 완료", rewards.createRule(request));
    }

    @PatchMapping("/reward-rules/{rewardId}")
    ApiResponse<AdminRewardMapper.RuleRow> updateRule(@PathVariable("rewardId") @Positive long id,
            @Valid @RequestBody RuleRequest request) {
        return ApiResponse.success("보상 규칙 수정 완료", rewards.updateRule(id, request));
    }

    enum Rarity { COMMON, RARE, EPIC, LEGENDARY }
    enum Condition { FIRST_VISIT }

    record ObjectRequest(@Size(max = 50) String objectCode, @Size(max = 100) String name,
                         @Size(max = 10000) String description, @Size(max = 30) String category, Rarity rarity,
                         @Size(max = 500) String imageUrl, @Positive Integer width, @Positive Integer height,
                         Boolean isRotatable, Boolean isActive) {}

    record RuleRequest(@Positive Long attractionId, @Positive Integer typeId, @Positive Long objectId,
                       Condition conditionType, Boolean isActive) {}
}
