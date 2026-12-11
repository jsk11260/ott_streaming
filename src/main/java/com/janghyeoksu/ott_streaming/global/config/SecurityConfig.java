package com.janghyeoksu.ott_streaming.global.config;

import com.janghyeoksu.ott_streaming.global.security.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 1. 정적 리소스(HTML, HLS 영상 조각) 및 회원가입·로그인은 누구나 접근 허용
                        .requestMatchers("/", "/index.html", "/admin.html", "/hls/**", "/api/v1/auth/signup", "/api/v1/auth/login").permitAll()
                        // 2. 콘텐츠 목록 조회(GET)는 비로그인 사용자도 허용
                        .requestMatchers(HttpMethod.GET, "/api/v1/contents/**").permitAll()
                        // 3. 콘텐츠 등록(POST), 수정(PUT), 삭제(DELETE)는 ADMIN 권한만 허용
                        .requestMatchers("/api/v1/contents/**").hasRole("ADMIN")
                        // 4. 이용권 변경(/api/v1/auth/plan) 및 스트리밍 API는 로그인(JWT 토큰) 필수
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}

