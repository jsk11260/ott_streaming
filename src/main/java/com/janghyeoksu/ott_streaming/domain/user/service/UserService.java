package com.janghyeoksu.ott_streaming.domain.user.service;

import com.janghyeoksu.ott_streaming.domain.history.service.StreamingSessionService;
import com.janghyeoksu.ott_streaming.domain.user.dto.LoginRequest;
import com.janghyeoksu.ott_streaming.domain.user.dto.SignupRequest;
import com.janghyeoksu.ott_streaming.domain.user.entity.User;
import com.janghyeoksu.ott_streaming.domain.user.repository.UserRepository;
import com.janghyeoksu.ott_streaming.global.error.BusinessException;
import com.janghyeoksu.ott_streaming.global.error.ErrorCode;
import com.janghyeoksu.ott_streaming.global.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final StreamingSessionService streamingSessionService;

    @Transactional
    public Long signup(SignupRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }

        User user = User.builder()
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .nickname(request.getNickname())
                .role(User.Role.USER)
                .planType(User.PlanType.FREE)
                .build();

        return userRepository.save(user).getId();
    }

    public Map<String, Object> login(LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_LOGIN));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BusinessException(ErrorCode.INVALID_LOGIN);
        }

        String token = jwtTokenProvider.createToken(user.getId(), user.getRole().name());
        return Map.of(
                "accessToken", token,
                "nickname", user.getNickname(),
                "planType", user.getPlanType().name(),
                "role", user.getRole().name()
        );
    }

    @Transactional
    public String updatePlan(Long userId, User.PlanType planType) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        user.changePlan(planType);
        return user.getPlanType().name();
    }

    @Transactional
    public String cancelPlan(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        user.changePlan(User.PlanType.FREE);
        streamingSessionService.terminateAllSessions(userId); // 진행 중인 시청 세션 모두 종료
        return user.getPlanType().name();
    }
}
