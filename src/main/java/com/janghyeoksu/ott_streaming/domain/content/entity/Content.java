package com.janghyeoksu.ott_streaming.domain.content.entity;

import com.janghyeoksu.ott_streaming.global.entity.BaseTimeEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "contents")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class Content extends BaseTimeEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Category category; // MOVIE, DRAMA, VARIETY

    private String actors;    // 출연 배우 (예: 이정재, 박해수)
    private String director;  // 감독 (예: 황동혁)
    private String thumbnailUrl;
    private Integer releaseYear;

    @Builder.Default
    private Long viewCount = 0L;

    public enum Category { MOVIE, DRAMA, VARIETY }

    // 콘텐츠 정보 수정 메서드
    public void update(String title, String description, Category category, String actors, String director) {
        this.title = title;
        this.description = description;
        this.category = category;
        this.actors = actors;
        this.director = director;
    }
}
