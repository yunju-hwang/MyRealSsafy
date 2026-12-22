package com.ssafy.myrealssafy.member.service;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.media.LocalImages;
import com.ssafy.myrealssafy.member.dto.MemberProfileResponse;
import com.ssafy.myrealssafy.member.mapper.MemberProfileMapper;
import java.net.URI;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

@Service
public class MemberProfileService {

    private final MemberProfileMapper mapper;
    private final LocalImages images;

    public MemberProfileService(MemberProfileMapper mapper, LocalImages images) {
        this.mapper = mapper;
        this.images = images;
    }

    public MemberProfileResponse getProfile(long memberId) {
        var profile = mapper.findActiveProfile(memberId);
        if (profile == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "MEMBER_NOT_FOUND", "회원 정보를 찾을 수 없습니다.");
        }
        return profile;
    }

    @Transactional
    public MemberProfileResponse updateProfile(long memberId, JsonNode changes) {
        if (!changes.isObject() || changes.isEmpty()) {
            throw invalid("수정할 정보를 입력해 주세요.");
        }
        for (String field : changes.propertyNames()) {
            if (!"nickname".equals(field) && !"profileImageUrl".equals(field)) {
                throw invalid("닉네임과 프로필 이미지 URL만 수정할 수 있습니다.");
            }
        }

        String nickname = null;
        if (changes.has("nickname")) {
            nickname = text(changes.get("nickname"), "닉네임을 입력해 주세요.");
            if (nickname.strip().isEmpty() || nickname.length() < 2 || nickname.length() > 30) {
                throw invalid("닉네임은 2자 이상 30자 이하여야 합니다.");
            }
        }

        // PATCH에서 필드 생략은 유지, 명시적인 null은 프로필 이미지 제거다.
        boolean updateImage = changes.has("profileImageUrl");
        String imageUrl = null;
        if (updateImage && !changes.get("profileImageUrl").isNull()) {
            imageUrl = text(changes.get("profileImageUrl"), "프로필 이미지 URL을 확인해 주세요.");
            if (imageUrl.startsWith("/")) {
                if (!images.isOwnPublicImage(memberId, imageUrl)) {
                    throw invalid("프로필 이미지는 본인이 PUBLIC으로 업로드한 이미지여야 합니다.");
                }
            } else {
                validateImageUrl(imageUrl);
            }
        }

        try {
            // 닉네임 중복은 동시에 요청되더라도 DB의 UNIQUE 제약으로 판단한다.
            mapper.updateProfile(memberId, nickname, updateImage, imageUrl);
        } catch (DuplicateKeyException exception) {
            throw new ApiException(HttpStatus.CONFLICT, "DUPLICATE_NICKNAME", "이미 사용 중인 닉네임입니다.");
        }
        return getProfile(memberId);
    }

    private static String text(JsonNode node, String message) {
        if (!node.isString()) {
            throw invalid(message);
        }
        return node.asString();
    }

    private static void validateImageUrl(String value) {
        try {
            URI url = URI.create(value);
            if (value.length() > 500 || url.getHost() == null || url.getUserInfo() != null
                    || !("http".equalsIgnoreCase(url.getScheme()) || "https".equalsIgnoreCase(url.getScheme()))) {
                throw invalid("프로필 이미지는 HTTP 또는 HTTPS URL이어야 합니다.");
            }
        } catch (IllegalArgumentException exception) {
            throw invalid("프로필 이미지 URL을 확인해 주세요.");
        }
    }

    private static ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message);
    }
}
