package com.ssafy.myrealssafy.admin;

import com.ssafy.myrealssafy.admin.AdminRewardController.Condition;
import com.ssafy.myrealssafy.admin.AdminRewardController.ObjectRequest;
import com.ssafy.myrealssafy.admin.AdminRewardController.Rarity;
import com.ssafy.myrealssafy.admin.AdminRewardController.RuleRequest;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.net.URI;
import java.util.List;
import java.util.Objects;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AdminRewardService {
    private final AdminRewardMapper mapper;

    AdminRewardService(AdminRewardMapper mapper) { this.mapper = mapper; }

    @Transactional(readOnly = true)
    public Page<AdminRewardMapper.ObjectRow> objects(int page, int size, String sort) {
        boolean descending = descending(sort);
        long total = mapper.countObjects();
        long offset = (long) page * size;
        return page(offset < total ? mapper.objects(descending, size, offset) : List.of(), page, size, total);
    }

    @Transactional(readOnly = true)
    public Page<AdminRewardMapper.RuleRow> rules(int page, int size, String sort) {
        boolean descending = descending(sort);
        long total = mapper.countRules();
        long offset = (long) page * size;
        return page(offset < total ? mapper.rules(descending, size, offset) : List.of(), page, size, total);
    }

    @Transactional
    public AdminRewardMapper.ObjectRow createObject(ObjectRequest request) {
        var data = new ObjectRequest(request.objectCode(), request.name(), request.description(), request.category(),
                or(request.rarity(), Rarity.COMMON), request.imageUrl(), request.width(), request.height(),
                or(request.isRotatable(), false), or(request.isActive(), true));
        validateObject(data);
        var row = new AdminRewardMapper.NewObject(data);
        try {
            if (mapper.insertObject(row) != 1 || row.id == null) throw new IllegalStateException("오브젝트 저장에 실패했습니다.");
        } catch (DuplicateKeyException ex) {
            throw conflict("OBJECT_CODE_CONFLICT", "이미 사용 중인 오브젝트 코드입니다.");
        }
        return mapper.findObject(row.id);
    }

    @Transactional
    public AdminRewardMapper.ObjectRow updateObject(long id, ObjectRequest request) {
        var current = mapper.lockObject(id);
        if (current == null) throw missing("오브젝트를 찾을 수 없습니다.");
        var data = new ObjectRequest(or(request.objectCode(), current.objectCode()), or(request.name(), current.name()),
                or(request.description(), current.description()), or(request.category(), current.category()),
                or(request.rarity(), current.rarity()), or(request.imageUrl(), current.imageUrl()),
                or(request.width(), current.width()), or(request.height(), current.height()),
                or(request.isRotatable(), current.isRotatable()), or(request.isActive(), current.isActive()));
        validateObjectFields(request);
        // 이미 획득 가능한 크기로 배치한 섬이 있으므로 획득 후 점유 규칙을 바꾸지 않는다.
        if ((data.width() != current.width() || data.height() != current.height()
                || data.isRotatable() != current.isRotatable()) && mapper.isOwned(id)) {
            throw conflict("OBJECT_GEOMETRY_IN_USE", "획득된 오브젝트의 크기와 회전 설정은 변경할 수 없습니다.");
        }
        try {
            mapper.updateObject(id, data);
        } catch (DuplicateKeyException ex) {
            throw conflict("OBJECT_CODE_CONFLICT", "이미 사용 중인 오브젝트 코드입니다.");
        }
        return mapper.findObject(id);
    }

    @Transactional
    public AdminRewardMapper.RuleRow createRule(RuleRequest request) {
        if (request.conditionType() == null) throw invalid("보상 조건을 입력해 주세요.");
        var data = new RuleRequest(request.attractionId(), request.typeId(), request.objectId(),
                request.conditionType(), or(request.isActive(), true));
        validateRule(data);
        var row = new AdminRewardMapper.NewRule(data);
        try {
            if (mapper.insertRule(row) != 1 || row.id == null) throw new IllegalStateException("보상 규칙 저장에 실패했습니다.");
        } catch (DuplicateKeyException ex) {
            throw duplicateRule();
        }
        return mapper.findRule(row.id);
    }

    @Transactional
    public AdminRewardMapper.RuleRow updateRule(long id, RuleRequest request) {
        var current = mapper.lockRule(id);
        if (current == null) throw missing("보상 규칙을 찾을 수 없습니다.");
        boolean targetProvided = request.attractionId() != null || request.typeId() != null;
        var data = new RuleRequest(targetProvided ? request.attractionId() : current.attractionId(),
                targetProvided ? request.typeId() : current.typeId(), or(request.objectId(), current.objectId()),
                Condition.FIRST_VISIT, or(request.isActive(), current.isActive()));
        boolean identityChanged = !Objects.equals(data.attractionId(), current.attractionId())
                || !Objects.equals(data.typeId(), current.typeId()) || data.objectId() != current.objectId();
        if (identityChanged && mapper.hasGrants(id)) {
            throw conflict("REWARD_RULE_IN_USE", "지급 이력이 있는 규칙의 대상과 오브젝트는 변경할 수 없습니다.");
        }
        validateRule(data);
        try {
            mapper.updateRule(id, data);
        } catch (DuplicateKeyException ex) {
            throw duplicateRule();
        }
        return mapper.findRule(id);
    }

    private void validateRule(RuleRequest data) {
        if ((data.attractionId() == null) == (data.typeId() == null) || data.objectId() == null) {
            throw invalid("관광지 또는 관광지 유형 중 하나와 지급 오브젝트를 지정해 주세요.");
        }
        if (data.attractionId() != null ? !mapper.attractionExists(data.attractionId()) : !mapper.typeExists(data.typeId())) {
            throw missing("보상 대상 관광지 또는 유형을 찾을 수 없습니다.");
        }
        var object = mapper.lockObject(data.objectId());
        if (object == null) throw missing("지급 오브젝트를 찾을 수 없습니다.");
        if (data.isActive() && !object.isActive()) throw invalid("활성 오브젝트만 활성 보상 규칙에 지정할 수 있습니다.");
    }

    private static void validateObject(ObjectRequest data) {
        if (data.objectCode() == null || data.name() == null || data.category() == null || data.imageUrl() == null
                || data.width() == null || data.height() == null) throw invalid("오브젝트 필수 정보를 입력해 주세요.");
        validateObjectFields(data);
    }

    private static void validateObjectFields(ObjectRequest data) {
        if (blank(data.objectCode()) || blank(data.name()) || blank(data.category())
                || (data.imageUrl() != null && !validUrl(data.imageUrl()))) {
            throw invalid("오브젝트 코드, 이름, 분류와 이미지 URL을 확인해 주세요.");
        }
    }

    private static boolean blank(String value) { return value != null && value.isBlank(); }

    private static boolean validUrl(String value) {
        try {
            var uri = URI.create(value);
            return (value.startsWith("/") && !value.startsWith("//") && uri.getRawAuthority() == null)
                    || (uri.getHost() != null && uri.getUserInfo() == null
                    && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private static boolean descending(String sort) {
        return switch (sort) {
            case "createdAt,desc" -> true;
            case "createdAt,asc" -> false;
            default -> throw invalid("지원하지 않는 정렬 방식입니다.");
        };
    }

    private static <T> T or(T value, T fallback) { return value == null ? fallback : value; }
    private static <T> Page<T> page(List<T> content, int page, int size, long total) {
        long pages = total / size + (total % size == 0 ? 0 : 1);
        return new Page<>(content, page, size, total, pages, (long) page + 1 < pages);
    }

    private static ApiException duplicateRule() { return conflict("REWARD_RULE_CONFLICT", "대상에 최초 방문 보상 규칙이 이미 있습니다."); }
    private static ApiException conflict(String code, String message) { return new ApiException(HttpStatus.CONFLICT, code, message); }
    private static ApiException invalid(String message) { return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message); }
    private static ApiException missing(String message) { return new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", message); }

    record Page<T>(List<T> content, int page, int size, long totalElements, long totalPages, boolean hasNext) {}
}
