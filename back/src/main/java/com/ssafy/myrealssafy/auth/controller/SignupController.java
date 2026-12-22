package com.ssafy.myrealssafy.auth.controller;

import com.ssafy.myrealssafy.auth.dto.SignupRequest;
import com.ssafy.myrealssafy.auth.dto.SignupResponse;
import com.ssafy.myrealssafy.auth.service.SignupAvailabilityService;
import com.ssafy.myrealssafy.auth.service.SignupService;
import com.ssafy.myrealssafy.auth.service.SignupEmailVerificationService;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SignupController {

    private final SignupService signupService;

    private final SignupAvailabilityService availability;

    private final SignupEmailVerificationService verification;

    public SignupController(SignupService signupService, SignupAvailabilityService availability,
                            SignupEmailVerificationService verification) {
        this.signupService = signupService;
        this.availability = availability;
        this.verification = verification;
    }

    @PostMapping(path = "/api/v1/auth/signup", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<SignupResponse> signup(@Valid @RequestBody SignupRequest request) {
        return ApiResponse.success("회원가입이 완료되었습니다.", signupService.signup(request));
    }

    @PostMapping(path = "/api/v1/auth/signup/email-verification", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> requestEmailVerification(@Valid @RequestBody EmailVerificationRequest form,
                                                         HttpServletRequest request) {
        verification.request(form.email(), request.getRemoteAddr());
        return ResponseEntity.accepted().cacheControl(CacheControl.noStore()).build();
    }

    public record EmailVerificationRequest(@NotBlank @Email @Size(max = 255) String email) {}

    @GetMapping("/api/v1/auth/check-id")
    public ResponseEntity<ApiResponse<AvailabilityResponse>> checkLoginId(
            @RequestParam("loginId") @NotBlank @Pattern(regexp = SignupRequest.LOGIN_ID_PATTERN) String loginId,
            HttpServletRequest request) {
        return availabilityResponse(availability.isLoginIdAvailable(loginId, request.getRemoteAddr()));
    }

    @GetMapping("/api/v1/auth/check-email")
    public ResponseEntity<ApiResponse<AvailabilityResponse>> checkEmail(
            @RequestParam("email") @NotBlank @Email @Size(max = 255) String email,
            HttpServletRequest request) {
        return availabilityResponse(availability.isEmailAvailable(email, request.getRemoteAddr()));
    }

    private ResponseEntity<ApiResponse<AvailabilityResponse>> availabilityResponse(boolean available) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("중복 확인 완료", new AvailabilityResponse(available)));
    }

    public record AvailabilityResponse(boolean available) {}
}
