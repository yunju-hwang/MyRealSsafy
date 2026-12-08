package com.ssafy.myrealssafy.auth.service;

import com.ssafy.myrealssafy.auth.mapper.SignupMapper;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class SignupAvailabilityService {

    private static final long MAX_CHECKS = 20;
    private static final RedisScript<Long> RECORD_CHECK = RedisScript.of("""
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then redis.call('EXPIRE', KEYS[1], 60) end
            return count
            """, Long.class);

    private final SignupMapper mapper;
    private final StringRedisTemplate redis;
    private final String keyPrefix;

    public SignupAvailabilityService(SignupMapper mapper, StringRedisTemplate redis,
                                     @Value("${app.auth.redis-key-prefix}") String keyPrefix) {
        this.mapper = mapper;
        this.redis = redis;
        this.keyPrefix = keyPrefix;
    }

    public boolean isLoginIdAvailable(String loginId, String clientAddress) {
        enforceLimit(clientAddress);
        return !mapper.existsByLoginId(loginId);
    }

    public boolean isEmailAvailable(String email, String clientAddress) {
        enforceLimit(clientAddress);
        return !mapper.existsByEmail(email);
    }

    private void enforceLimit(String clientAddress) {
        // 두 조회 API는 접속 주소당 같은 1분 한도를 사용한다.
        Long count;
        try {
            count = redis.execute(RECORD_CHECK, List.of(keyPrefix + ":auth:availability:" + clientAddress));
        } catch (DataAccessException exception) {
            count = null;
        }
        if (count == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE",
                    "잠시 후 중복 확인을 다시 시도해 주세요.");
        }
        if (count > MAX_CHECKS) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED",
                    "중복 확인 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.");
        }
    }
}
