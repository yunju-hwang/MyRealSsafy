package com.ssafy.myrealssafy.auth.service;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class PasswordResetMail {

    private static final Logger LOG = LoggerFactory.getLogger(PasswordResetMail.class);
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final JsonMapper json;
    private final String apiKey;
    private final String sender;
    private final String resetPage;

    public PasswordResetMail(JsonMapper json, @Value("${app.auth.reset-mail-api-key}") String apiKey,
                             @Value("${app.auth.reset-mail-from}") String sender,
                             @Value("${app.auth.reset-page-url}") String resetPage) {
        this.json = json;
        this.apiKey = apiKey;
        this.sender = sender;
        this.resetPage = resetPage;
    }

    public void requireConfigured() {
        if (apiKey.isBlank() || sender.isBlank()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE",
                    "인증 이메일을 이용할 수 없습니다.");
        }
    }

    public void send(String email, String token) {
        // URL fragment로 전달해 최초 페이지 요청 URL에 토큰이 포함되지 않도록 한다.
        sendMail(email, "MyRealSsafy 비밀번호 재설정",
                "아래 링크에서 10분 이내에 비밀번호를 재설정해 주세요.\n" + resetPage + "#token=" + token);
    }

    public void sendSignupVerification(String email, String code) {
        sendMail(email, "MyRealSsafy 회원가입 이메일 인증",
                "회원가입 화면에 아래 코드를 입력해 주세요. 코드는 10분 동안 유효합니다.\n" + code);
    }

    private void sendMail(String email, String subject, String text) {
        String body = json.writeValueAsString(Map.of("from", sender, "to", List.of(email),
                "subject", subject, "text", text));
        var request = HttpRequest.newBuilder(URI.create("https://api.resend.com/emails"))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();

        // 메일 제공자의 응답 시간이나 실패가 가입 여부 응답에 반영되지 않게 한다.
        client.sendAsync(request, HttpResponse.BodyHandlers.discarding()).whenComplete((response, failure) -> {
            if (failure != null || response.statusCode() / 100 != 2) {
                LOG.warn("Auth email delivery request failed");
            }
        });
    }
}
