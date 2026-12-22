package com.ssafy.myrealssafy.auth.service;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
class SocialOAuthClient {
    private final RestClient client;
    private final JsonMapper json = JsonMapper.builder().build();
    private final Map<Provider, Credentials> credentials;

    SocialOAuthClient(@Value("${app.social.kakao-id}") String kakaoId,
                      @Value("${app.social.kakao-secret}") String kakaoSecret,
                      @Value("${app.social.kakao-callback}") String kakaoCallback,
                      @Value("${app.social.naver-id}") String naverId,
                      @Value("${app.social.naver-secret}") String naverSecret,
                      @Value("${app.social.naver-callback}") String naverCallback) {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        client = RestClient.builder().requestFactory(factory).build();
        credentials = Map.of(Provider.KAKAO, new Credentials(kakaoId, kakaoSecret, kakaoCallback),
                Provider.NAVER, new Credentials(naverId, naverSecret, naverCallback));
    }

    URI authorize(Provider provider, String state) {
        return authorize(provider, state, false);
    }

    URI authorize(Provider provider, String state, boolean reauthenticate) {
        var config = configured(provider);
        var builder = UriComponentsBuilder.fromUriString(provider.authorizeUrl)
                .queryParam("response_type", "code").queryParam("client_id", "{client}")
                .queryParam("redirect_uri", "{callback}").queryParam("state", "{state}");
        if (reauthenticate && provider == Provider.KAKAO) builder.queryParam("prompt", "login");
        return builder.encode().buildAndExpand(config.id(), config.callback(), state).toUri();
    }

    Identity exchange(Provider provider, String code, String state) {
        var config = configured(provider);
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", config.id());
        if (!config.secret().isBlank()) form.add("client_secret", config.secret());
        form.add("code", code);
        if (provider == Provider.NAVER) {
            form.add("state", state);
        } else {
            form.add("redirect_uri", config.callback());
        }
        String stage = "TOKEN";
        try {
            var token = readJson(client.post().uri(provider.tokenUrl).contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .accept(MediaType.APPLICATION_JSON).body(form).retrieve().body(String.class));
            String accessToken = token.path("access_token").asText("");
            if (accessToken.isBlank()) throw providerFailure(provider, stage, token.path("error").asText(""));

            stage = "PROFILE";
            var profile = readJson(client.get().uri(provider.profileUrl).accept(MediaType.APPLICATION_JSON)
                    .headers(headers -> headers.setBearerAuth(accessToken)).retrieve().body(String.class));
            if (provider == Provider.NAVER && !"00".equals(profile.path("resultcode").asText(""))) {
                throw providerFailure(provider, stage, "");
            }
            try {
                return parse(provider, profile);
            } catch (ApiException ex) {
                throw providerFailure(provider, stage, "");
            }
        } catch (RestClientResponseException ex) {
            throw providerFailure(provider, stage, readJson(ex.getResponseBodyAsString()).path("error").asText(""));
        } catch (RestClientException ex) {
            throw providerFailure(provider, stage, "");
        }
    }

    private JsonNode readJson(String body) {
        if (body == null || body.isBlank()) return json.createObjectNode();
        try {
            var parsed = json.readTree(body);
            return parsed != null && parsed.isObject() ? parsed : json.createObjectNode();
        } catch (tools.jackson.core.JacksonException ex) {
            return json.createObjectNode();
        }
    }

    private static ApiException providerFailure(Provider provider, String stage, String error) {
        String name = provider == Provider.NAVER ? "네이버" : "카카오";
        if ("TOKEN".equals(stage)) {
            if ("invalid_client".equals(error) || "unauthorized_client".equals(error)) {
                return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SOCIAL_PROVIDER_CREDENTIALS_REJECTED",
                        name + "에서 앱 인증 정보를 거부했습니다. Client ID와 Client Secret을 확인해 주세요.");
            }
            if ("invalid_grant".equals(error) || "invalid_request".equals(error)) {
                return new ApiException(HttpStatus.BAD_GATEWAY, "SOCIAL_TOKEN_REQUEST_REJECTED",
                        name + "에서 토큰 발급 요청을 거부했습니다. 콜백 주소를 확인하고 로그인 버튼부터 다시 시도해 주세요.");
            }
            return new ApiException(HttpStatus.BAD_GATEWAY, "SOCIAL_TOKEN_FAILED", name + " 접근 토큰을 받지 못했습니다.");
        }
        return new ApiException(HttpStatus.BAD_GATEWAY, "SOCIAL_PROFILE_FAILED", name + " 회원 프로필을 받지 못했습니다.");
    }

    static Identity parse(Provider provider, JsonNode profile) {
        if (profile == null) throw invalidResponse();
        JsonNode account = provider == Provider.KAKAO ? profile.path("kakao_account") : profile.path("response");
        String subject = (provider == Provider.KAKAO ? profile : account).path("id").asText("");
        if (subject.isBlank() || subject.length() > 255) throw invalidResponse();
        String email = account.path("email").asText("");
        boolean verified = provider == Provider.KAKAO && account.path("is_email_verified").asBoolean(false)
                && account.path("is_email_valid").asBoolean(false);
        if (email.length() > 255 || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")
                || provider == Provider.KAKAO && !verified) {
            email = null;
        }
        return new Identity(subject, email, email != null && verified);
    }

    private Credentials configured(Provider provider) {
        var config = credentials.get(provider);
        if (config.id().isBlank() || (provider == Provider.NAVER && config.secret().isBlank())
                || !validCallback(provider, config.callback())) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SOCIAL_PROVIDER_NOT_CONFIGURED",
                    provider.name() + " 로그인 키와 콜백 주소를 확인해 주세요.");
        }
        if (provider == Provider.NAVER && config.id().equals(config.secret())) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SOCIAL_PROVIDER_NOT_CONFIGURED",
                    "네이버 Client ID와 Client Secret에 같은 값이 설정되어 있습니다. 개발자센터의 Client Secret을 확인해 주세요.");
        }
        return config;
    }

    private static boolean validCallback(Provider provider, String value) {
        try {
            URI uri = URI.create(value);
            String host = uri.getHost();
            return host != null && uri.getRawUserInfo() == null && uri.getRawFragment() == null
                    && ("https".equalsIgnoreCase(uri.getScheme()) || ("http".equalsIgnoreCase(uri.getScheme())
                    && ("localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host) || "[::1]".equals(host))))
                    && uri.getPath().equalsIgnoreCase("/api/v1/auth/social/" + provider.name() + "/callback");
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private static ApiException invalidResponse() {
        return new ApiException(HttpStatus.BAD_GATEWAY, "EXTERNAL_API_ERROR", "소셜 인증 서비스 응답을 확인할 수 없습니다.");
    }

    enum Provider {
        KAKAO("https://kauth.kakao.com/oauth/authorize", "https://kauth.kakao.com/oauth/token", "https://kapi.kakao.com/v2/user/me"),
        NAVER("https://nid.naver.com/oauth2.0/authorize", "https://nid.naver.com/oauth2.0/token", "https://openapi.naver.com/v1/nid/me");

        private final String authorizeUrl;
        private final String tokenUrl;
        private final String profileUrl;

        Provider(String authorizeUrl, String tokenUrl, String profileUrl) {
            this.authorizeUrl = authorizeUrl;
            this.tokenUrl = tokenUrl;
            this.profileUrl = profileUrl;
        }
    }

    private record Credentials(String id, String secret, String callback) {
        Credentials { id = id.strip(); secret = secret.strip(); callback = callback.strip(); }
    }
    record Identity(String subject, String email, boolean emailVerified) {}
}
