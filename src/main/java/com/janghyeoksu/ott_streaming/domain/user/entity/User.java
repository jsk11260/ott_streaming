package com.janghyeoksu.ott_streaming.domain.user.entity;

import com.janghyeoksu.ott_streaming.global.entity.BaseTimeEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class User extends BaseTimeEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false)
    private String nickname;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role; // USER, ADMIN

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PlanType planType; // FREE(0대), BASIC(1대), STANDARD(2대), PREMIUM(4대)

    public enum Role { USER, ADMIN }

    @Getter
    @RequiredArgsConstructor
    public enum PlanType {
        FREE(0), BASIC(1), STANDARD(2), PREMIUM(4);
        private final int maxConcurrentStreams; // 동시 접속 허용 기기 수
    }

    public void changePlan(PlanType planType) {
        this.planType = planType;
    }
}