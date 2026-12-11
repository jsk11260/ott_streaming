package com.janghyeoksu.ott_streaming.domain.episode.controller;

import com.janghyeoksu.ott_streaming.domain.content.entity.Content;
import com.janghyeoksu.ott_streaming.domain.content.repository.ContentRepository;
import com.janghyeoksu.ott_streaming.domain.episode.entity.Episode;
import com.janghyeoksu.ott_streaming.domain.episode.repository.EpisodeRepository;
import com.janghyeoksu.ott_streaming.domain.episode.service.VideoEncodingService;
import com.janghyeoksu.ott_streaming.global.common.ApiResponse;
import com.janghyeoksu.ott_streaming.global.error.BusinessException;
import com.janghyeoksu.ott_streaming.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/episodes")
@RequiredArgsConstructor
public class EpisodeController {

    private final ContentRepository contentRepository;
    private final EpisodeRepository episodeRepository;
    private final VideoEncodingService videoEncodingService;

    @Value("${file.upload-dir}")
    private String uploadDir;

    // 1. 영상 업로드 및 비동기 인코딩 시작
    @PostMapping("/upload")
    public ApiResponse<Long> uploadVideo(
            @RequestParam("title") String title,
            @RequestParam("file") MultipartFile file) throws IOException {

        // 테스트용 부모 콘텐츠 생성
        Content content = contentRepository.save(Content.builder()
                .title(title)
                .category(Content.Category.MOVIE)
                .build());

        // 원본 파일 로컬 저장
        Path dirPath = Paths.get(uploadDir);
        Files.createDirectories(dirPath);
        String savedFileName = UUID.randomUUID() + "_" + file.getOriginalFilename();
        Path filePath = dirPath.resolve(savedFileName);
        file.transferTo(filePath);

        // DB 저장 (상태: PROCESSING)
        Episode episode = episodeRepository.save(Episode.builder()
                .content(content)
                .episodeNumber(1)
                .title(title + " 1화")
                .originalVideoUrl(filePath.toString())
                .encodingStatus(Episode.EncodingStatus.PROCESSING)
                .build());

        // 비동기 FFmpeg 인코딩 트리거 (즉시 응답 반환)
        videoEncodingService.encodeToHls(episode.getId(), filePath.toAbsolutePath().toString());

        return ApiResponse.ok(episode.getId(), "업로드 완료. 백그라운드에서 인코딩이 진행됩니다.");
    }

    // 2. 스트리밍 URL 조회
    @GetMapping("/{episodeId}/stream")
    public ApiResponse<String> getStreamUrl(@PathVariable Long episodeId) {
        Episode episode = episodeRepository.findById(episodeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.EPISODE_NOT_FOUND));

        if (episode.getEncodingStatus() != Episode.EncodingStatus.COMPLETED) {
            return ApiResponse.error("아직 영상 인코딩 중입니다. 현재 상태: " + episode.getEncodingStatus());
        }
        return ApiResponse.ok(episode.getHlsPlaylistUrl());
    }
}