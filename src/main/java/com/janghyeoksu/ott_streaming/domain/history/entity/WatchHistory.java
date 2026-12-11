package com.janghyeoksu.ott_streaming.domain.history.entity;

import com.janghyeoksu.ott_streaming.domain.episode.entity.Episode;
import com.janghyeoksu.ott_streaming.domain.user.entity.User;
import com.janghyeoksu.ott_streaming.global.entity.BaseTimeEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "watch_histories", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"user_id", "episode_id"})
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class WatchHistory extends BaseTimeEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "episode_id", nullable = false)
    private Episode episode;

    @Column(nullable = false)
    private Integer lastWatchedSeconds;

    @Builder.Default
    private Boolean isCompleted = false;

    public void updateProgress(int seconds, boolean isCompleted) {
        this.lastWatchedSeconds = seconds;
        this.isCompleted = isCompleted;
    }
}