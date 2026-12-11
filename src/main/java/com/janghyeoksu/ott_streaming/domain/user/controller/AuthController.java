package com.janghyeoksu.ott_streaming.domain.user.controller;

import com.janghyeoksu.ott_streaming.domain.user.dto.LoginRequest;
import com.janghyeoksu.ott_streaming.domain.user.dto.SignupRequest;
import com.janghyeoksu.ott_streaming.domain.user.entity.User;
import com.janghyeoksu.ott_streaming.domain.user.service.UserService;
import com.janghyeoksu.ott_streaming.global.common.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;

    @PostMapping("/signup")
    public ApiResponse<Long> signup(@Valid @RequestBody SignupRequest request) {
        Long userId = userService.signup(request);
        return ApiResponse.ok(userId, "회원가입이 완료되었습니다.");
    }

    @PostMapping("/login")
    public ApiResponse<Map<String, Object>> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(userService.login(request), "로그인에 성공했습니다.");
    }

    @PatchMapping("/plan")
    public ApiResponse<String> updatePlan(
            @AuthenticationPrincipal Long userId,
            @RequestBody Map<String, String> body) {
        User.PlanType newPlan = User.PlanType.valueOf(body.get("planType"));
        String updatedPlan = userService.updatePlan(userId, newPlan);
        return ApiResponse.ok(updatedPlan, "이용권이 " + updatedPlan + "으로 변경되었습니다.");
    }

    @DeleteMapping("/plan")
    public ApiResponse<String> cancelPlan(@AuthenticationPrincipal Long userId) {
        String canceledPlan = userService.cancelPlan(userId);
        return ApiResponse.ok(canceledPlan, "이용권이 해지되어 FREE 등급으로 전환되었습니다.");
    }
}

