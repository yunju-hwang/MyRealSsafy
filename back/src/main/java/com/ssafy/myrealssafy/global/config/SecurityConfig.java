package com.ssafy.myrealssafy.global.config;

import com.ssafy.myrealssafy.auth.service.LoginTokenService;
import com.ssafy.myrealssafy.global.api.ErrorResponse;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, UrlBasedCorsConfigurationSource corsSource,
                                            JsonMapper jsonMapper, LoginTokenService tokens) throws Exception {
        // 회원가입과 로그인은 인증 쿠키를 요구하지 않는 공개 JSON API다.
        var signup = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/auth/signup");
        var signupEmailVerification = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/v1/auth/signup/email-verification");
        var login = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/auth/login");
        // 재발급의 쿠키와 허용 Origin은 컨트롤러 및 CORS 설정에서 검증한다.
        var refresh = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/auth/refresh");
        var logout = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/auth/logout");
        var checkId = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/api/v1/auth/check-id");
        var checkEmail = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/api/v1/auth/check-email");
        var resetRequest = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/v1/auth/password/reset-request");
        var reset = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/v1/auth/password/reset");
        var socialAuthorize = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.GET, "/api/v1/auth/social/{provider}/authorize");
        var socialCallback = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.GET, "/api/v1/auth/social/{provider}/callback");
        var publicAuth = new OrRequestMatcher(signup, signupEmailVerification, login, refresh, checkId, checkEmail, resetRequest, reset,
                socialAuthorize, socialCallback);
        var changePassword = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.PATCH, "/api/v1/members/me/password");
        var authorizeSocialWithdrawal = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/v1/auth/social/{provider}/withdrawal/authorize");
        var confirmSocialWithdrawal = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.DELETE, "/api/v1/auth/social/withdrawal");
        var authorizeSocialLink = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/v1/auth/social/{provider}/link/authorize");
        var confirmSocialLink = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/v1/auth/social/link");
        var withdraw = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.DELETE, "/api/v1/members/me");
        var updateProfile = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/v1/members/me");
        var replacePreferences = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.PUT, "/api/v1/members/me/preferences");
        var addBookmark = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/v1/attractions/{attractionId}/bookmark");
        var removeBookmark = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.DELETE, "/api/v1/attractions/{attractionId}/bookmark");
        var createPlan = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/plans");
        var patchPlan = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/v1/plans/{planId}");
        var deletePlan = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.DELETE, "/api/v1/plans/{planId}");
        var addPlanItem = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/v1/plans/{planId}/days/{dayId}/items");
        var deletePlanItem = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.DELETE, "/api/v1/plans/{planId}/items/{itemId}");
        var reorderPlanItems = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.PUT, "/api/v1/plans/{planId}/items/order");
        var optimizeRoute = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/v1/plans/{planId}/route-optimization");
        var createExpense = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/v1/plans/{planId}/expenses");
        var patchExpense = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.PATCH, "/api/v1/plans/{planId}/expenses/{expenseId}");
        var removeExpense = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.DELETE, "/api/v1/plans/{planId}/expenses/{expenseId}");
        var patchPlanStatus = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.PATCH, "/api/v1/plans/{planId}/status");
        var patchPlanVisibility = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.PATCH, "/api/v1/plans/{planId}/visibility");
        var copyPlan = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/v1/plans/{planId}/copy");
        var createAiConversation = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/v1/ai/conversations");
        var deleteAiConversation = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.DELETE, "/api/v1/ai/conversations/{conversationId}");
        var sendAiMessage = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/v1/ai/conversations/{conversationId}/messages");
        var createSuggestion = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/v1/ai/plan-suggestions");
        var recommendTransport = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/v1/transport/recommendations");
        var approveSuggestion = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/v1/ai/plan-suggestions/{suggestionId}/approve");
        var rejectSuggestion = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/v1/ai/plan-suggestions/{suggestionId}/reject");
        var verifyVisit = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/visits");
        var verifyRegionArrival = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/v1/visits/region-arrivals");
        var checkRegionArrival = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, "/api/v1/visits/region-arrivals/availability");
        var createPlanShare = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/plans/{planId}/shares");
        var acceptPlanShare = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/plans/shares/accept");
        var revokePlanShare = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.DELETE, "/api/v1/plans/{planId}/shares/{shareId}");
        var saveIslandPlacements = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.PUT, "/api/v1/islands/me/placements");
        var updateIsland = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/v1/islands/me");
        var addIslandLike = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/islands/{islandId}/likes");
        var removeIslandLike = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.DELETE, "/api/v1/islands/{islandId}/likes");
        var draftRecord = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/visits/{visitId}/records/draft");
        var createFreeRecord = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/records");
        var uploadImage = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/media/images");
        var importImage = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/media/images/from-url");
        var createRecord = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/visits/{visitId}/records");
        var updateRecord = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/v1/records/{recordId}");
        var deleteRecord = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.DELETE, "/api/v1/records/{recordId}");
        var addRecordPhoto = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/records/{recordId}/photos");
        var deleteRecordPhoto = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.DELETE, "/api/v1/records/{recordId}/photos/{photoId}");
        var createHotPlace = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/hot-places");
        var updateHotPlace = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/v1/hot-places/{hotPlaceId}");
        var deleteHotPlace = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.DELETE, "/api/v1/hot-places/{hotPlaceId}");
        var createPost = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/posts");
        var editPost = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/v1/posts/{postId}");
        var deletePost = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.DELETE, "/api/v1/posts/{postId}");
        var addComment = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/posts/{postId}/comments");
        var editComment = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/v1/comments/{commentId}");
        var deleteComment = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.DELETE, "/api/v1/comments/{commentId}");
        var likePost = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PUT, "/api/v1/posts/{postId}/likes/me");
        var unlikePost = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.DELETE, "/api/v1/posts/{postId}/likes/me");
        var acceptAnswer = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/v1/posts/{postId}/accepted-answer");
        var readNotification = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/v1/notifications/{notificationId}/read");
        var readAllNotifications = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/v1/notifications/read-all");
        var createNotice = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/admin/notices");
        var editNotice = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/v1/admin/notices/{noticeId}");
        var uploadAiDocument = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/ai/documents");
        var deleteAiDocument = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.DELETE, "/api/v1/ai/documents/{documentId}");
        var deleteNotice = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.DELETE, "/api/v1/admin/notices/{noticeId}");
        var createObject = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/admin/objects");
        var editObject = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/v1/admin/objects/{objectId}");
        var createRewardRule = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/admin/reward-rules");
        var editRewardRule = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/v1/admin/reward-rules/{rewardId}");
        var createAttraction = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/admin/attractions");
        var editAttraction = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/v1/admin/attractions/{attractionId}");
        var activateAttraction = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/v1/admin/attractions/{attractionId}/active");
        var syncAttractions = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/v1/admin/attractions/sync");
        var changeMemberStatus = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/v1/admin/members/{memberId}/status");
        var changePostStatus = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/v1/admin/posts/{postId}/status");
        var moderateComment = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.DELETE, "/api/v1/admin/comments/{commentId}");
        var hideHotPlace = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/v1/admin/hot-places/{hotPlaceId}/hidden");
        return http
                .addFilterBefore(new AccessTokenFilter(tokens, jsonMapper, publicAuth),
                        AuthorizationFilter.class)
                .csrf(csrf -> csrf.ignoringRequestMatchers(signup, signupEmailVerification, login, refresh, logout, changePassword, resetRequest, reset, withdraw, authorizeSocialWithdrawal, confirmSocialWithdrawal, authorizeSocialLink, confirmSocialLink, updateProfile, replacePreferences,
                        addBookmark, removeBookmark, createPlan, patchPlan, deletePlan, addPlanItem, deletePlanItem, reorderPlanItems, optimizeRoute, createExpense, patchExpense, removeExpense, patchPlanStatus, patchPlanVisibility, copyPlan, createAiConversation, deleteAiConversation, sendAiMessage, createSuggestion, recommendTransport, importImage, approveSuggestion, rejectSuggestion, verifyVisit, saveIslandPlacements, updateIsland, addIslandLike, removeIslandLike,
                        verifyRegionArrival, checkRegionArrival, createPlanShare, acceptPlanShare, revokePlanShare,
                        draftRecord, createRecord, createFreeRecord, uploadImage, updateRecord, deleteRecord, addRecordPhoto, deleteRecordPhoto, createHotPlace, updateHotPlace, deleteHotPlace,
                        createPost, editPost, deletePost, addComment, editComment, deleteComment, likePost, unlikePost, acceptAnswer,
                        uploadAiDocument, deleteAiDocument, readNotification, readAllNotifications, createNotice, editNotice, deleteNotice,
                        createObject, editObject, createRewardRule, editRewardRule,
                        createAttraction, editAttraction, activateAttraction, syncAttractions,
                        changeMemberStatus, changePostStatus, moderateComment, hideHotPlace))
                .cors(cors -> cors.configurationSource(corsSource))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(errors -> errors.authenticationEntryPoint((request, response, exception) -> {
                    response.setStatus(401);
                    response.setContentType("application/json;charset=UTF-8");
                    jsonMapper.writeValue(response.getOutputStream(),
                            ErrorResponse.of("UNAUTHORIZED", "인증이 필요합니다.", request.getRequestURI()));
                }).defaultAccessDeniedHandlerFor((request, response, exception) -> {
                    response.setStatus(403);
                    response.setContentType("application/json;charset=UTF-8");
                    jsonMapper.writeValue(response.getOutputStream(),
                            ErrorResponse.of("ACCESS_DENIED", "관리자 권한이 필요합니다.", request.getRequestURI()));
                }, new OrRequestMatcher(
                        PathPatternRequestMatcher.withDefaults().matcher("/api/v1/ai/documents"),
                        PathPatternRequestMatcher.withDefaults().matcher("/api/v1/ai/documents/{documentId}"))))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(publicAuth).permitAll()
                        .requestMatchers("/api/v1/admin/**", "/api/v1/ai/documents", "/api/v1/ai/documents/{documentId}").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/regions", "/api/v1/attraction-types", "/api/v1/tourism-news", "/api/v1/festivals",
                                "/api/v1/attractions", "/api/v1/attractions/nearby",
                                "/api/v1/attractions/{attractionId:[0-9-]+}", "/api/v1/islands/{islandId:[0-9]+}",
                                "/api/v1/members/{memberId:[0-9]+}/island", "/api/v1/records/{recordId:[0-9]+}", "/api/v1/hot-places",
                                "/api/v1/hot-places/{hotPlaceId:[0-9]+}", "/api/v1/posts", "/api/v1/posts/{postId:[0-9]+}",
                                "/api/v1/posts/{postId:[0-9]+}/comments", "/api/v1/notices",
                                "/api/v1/notices/{noticeId:[0-9]+}", "/api/v1/plans/{planId:[0-9]+}",
                                "/api/v1/media/public/{owner}/{file}", "/api/v1/external/weather").permitAll()
                        .requestMatchers("/actuator/health", "/swagger-ui.html", "/swagger-ui/**",
                                "/v3/api-docs/swagger-config", "/openapi.yaml").permitAll()
                        .anyRequest().authenticated())
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UrlBasedCorsConfigurationSource corsConfigurationSource(@Value("${app.frontend-url}") String frontendUrl) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of(frontendUrl));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/v1/**", configuration);
        return source;
    }
}
