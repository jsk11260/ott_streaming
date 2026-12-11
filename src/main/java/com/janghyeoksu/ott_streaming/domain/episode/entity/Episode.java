package com.janghyeoksu.ott_streaming.domain.episode.entity;

import com.janghyeoksu.ott_streaming.domain.content.entity.Content;
import com.janghyeoksu.ott_streaming.global.entity.BaseTimeEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "episodes")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class Episode extends BaseTimeEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "content_id", nullable = false)
    private Content content;

    private Integer episodeNumber;

    @Column(nullable = false)
    private String title;          // 회차별 소제목

    @Column(columnDefinition = "TEXT")
    private String description;    // 회차별 설명

    private String originalVideoUrl;
    private String hlsPlaylistUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EncodingStatus encodingStatus;

    public enum EncodingStatus { PENDING, PROCESSING, COMPLETED, FAILED }

    public void completeEncoding(String hlsPlaylistUrl) {
        this.hlsPlaylistUrl = hlsPlaylistUrl;
        this.encodingStatus = EncodingStatus.COMPLETED;
    }

    public void failEncoding() {
        this.encodingStatus = EncodingStatus.FAILED;
    }

    // 회차 정보 수정 메서드
    public void update(Integer episodeNumber, String title, String description) {
        this.episodeNumber = episodeNumber;
        this.title = title;
        this.description = description;
    }
}