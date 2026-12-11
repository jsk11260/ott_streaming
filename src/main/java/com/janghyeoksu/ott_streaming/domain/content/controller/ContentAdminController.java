package com.janghyeoksu.ott_streaming.domain.content.controller;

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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

@RestController
@RequestMapping("/api/v1/contents")
@RequiredArgsConstructor
public class ContentAdminController {

    private final ContentRepository contentRepository;
    private final EpisodeRepository episodeRepository;
    private final VideoEncodingService videoEncodingService;

    @Value("${file.upload-dir}")
    private String uploadDir;

    // 1. 전체 콘텐츠 및 회차 목록 조회 (사용자 & 관리자 공용)
    @GetMapping
    @Transactional(readOnly = true)
    public ApiResponse<List<Map<String, Object>>> getAllContents() {
        List<Content> contents = contentRepository.findAll();
        List<Map<String, Object>> result = new ArrayList<>();

        for (Content c : contents) {
            List<Episode> episodes = episodeRepository.findAllByContentIdOrderByEpisodeNumberAsc(c.getId());
            List<Map<String, Object>> epList = episodes.stream().map(e -> Map.<String, Object>of(
                    "id", e.getId(),
                    "episodeNumber", e.getEpisodeNumber(),
                    "title", e.getTitle(),
                    "description", e.getDescription() != null ? e.getDescription() : "",
                    "encodingStatus", e.getEncodingStatus().name()
            )).toList();

            result.add(Map.of(
                    "id", c.getId(),
                    "title", c.getTitle(),
                    "description", c.getDescription() != null ? c.getDescription() : "",
                    "category", c.getCategory().name(),
                    "actors", c.getActors() != null ? c.getActors() : "",
                    "director", c.getDirector() != null ? c.getDirector() : "",
                    "episodes", epList
            ));
        }
        return ApiResponse.ok(result);
    }

    // 2. [관리자] 신규 콘텐츠 + 1화 영상 업로드 동시 등록
    @PostMapping("/upload")
    public ApiResponse<Long> createContentWithEpisode(
            @RequestParam("title") String title,
            @RequestParam("description") String description,
            @RequestParam("category") Content.Category category,
            @RequestParam("actors") String actors,
            @RequestParam("director") String director,
            @RequestParam("episodeNumber") Integer episodeNumber,
            @RequestParam("episodeTitle") String episodeTitle,
            @RequestParam("episodeDescription") String episodeDescription,
            @RequestParam("file") MultipartFile file) throws IOException {

        Content content = contentRepository.save(Content.builder()
                .title(title)
                .description(description)
                .category(category)
                .actors(actors)
                .director(director)
                .build());

        saveAndEncodeEpisode(content, episodeNumber, episodeTitle, episodeDescription, file);
        return ApiResponse.ok(content.getId(), "콘텐츠 및 영상 등록이 완료되었습니다.");
    }

    // 3. [관리자] 기존 콘텐츠에 새 회차(에피소드) 영상 추가 업로드
    @PostMapping("/{contentId}/episodes")
    public ApiResponse<Long> addEpisode(
            @PathVariable Long contentId,
            @RequestParam("episodeNumber") Integer episodeNumber,
            @RequestParam("episodeTitle") String episodeTitle,
            @RequestParam("episodeDescription") String episodeDescription,
            @RequestParam("file") MultipartFile file) throws IOException {

        Content content = contentRepository.findById(contentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_INPUT));

        Long epId = saveAndEncodeEpisode(content, episodeNumber, episodeTitle, episodeDescription, file);
        return ApiResponse.ok(epId, "새 회차 영상이 등록되었습니다.");
    }

    // 4. [관리자] 콘텐츠 메타데이터 수정
    @PutMapping("/{contentId}")
    @Transactional
    public ApiResponse<Void> updateContent(
            @PathVariable Long contentId,
            @RequestBody Map<String, String> body) {
        Content content = contentRepository.findById(contentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_INPUT));

        content.update(
                body.get("title"),
                body.get("description"),
                Content.Category.valueOf(body.get("category")),
                body.get("actors"),
                body.get("director")
        );
        return ApiResponse.ok(null, "콘텐츠 정보가 수정되었습니다.");
    }

    // 5. [관리자] 회차(에피소드) 메타데이터 수정
    @PutMapping("/episodes/{episodeId}")
    @Transactional
    public ApiResponse<Void> updateEpisode(
            @PathVariable Long episodeId,
            @RequestBody Map<String, Object> body) {
        Episode episode = episodeRepository.findById(episodeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.EPISODE_NOT_FOUND));

        episode.update(
                Integer.parseInt(body.get("episodeNumber").toString()),
                body.get("title").toString(),
                body.get("description").toString()
        );
        return ApiResponse.ok(null, "회차 정보가 수정되었습니다.");
    }

    // 6. [관리자] 콘텐츠 전체 삭제 (하위 회차 포함)
    @DeleteMapping("/{contentId}")
    @Transactional
    public ApiResponse<Void> deleteContent(@PathVariable Long contentId) {
        episodeRepository.deleteAllByContentId(contentId);
        contentRepository.deleteById(contentId);
        return ApiResponse.ok(null, "콘텐츠가 삭제되었습니다.");
    }

    // 7. [관리자] 개별 회차(영상) 삭제
    @DeleteMapping("/episodes/{episodeId}")
    @Transactional
    public ApiResponse<Void> deleteEpisode(@PathVariable Long episodeId) {
        episodeRepository.deleteById(episodeId);
        return ApiResponse.ok(null, "영상이 삭제되었습니다.");
    }

    private Long saveAndEncodeEpisode(Content content, Integer epNum, String epTitle, String epDesc, MultipartFile file) throws IOException {
        Path dirPath = Paths.get(uploadDir);
        if (!Files.exists(dirPath)) Files.createDirectories(dirPath);

        String savedName = UUID.randomUUID() + "_" + file.getOriginalFilename();
        Path filePath = dirPath.resolve(savedName);
        file.transferTo(filePath);

        Episode episode = episodeRepository.save(Episode.builder()
                .content(content)
                .episodeNumber(epNum)
                .title(epTitle)
                .description(epDesc)
                .originalVideoUrl(filePath.toString())
                .encodingStatus(Episode.EncodingStatus.PROCESSING)
                .build());

        videoEncodingService.encodeToHls(episode.getId(), filePath.toAbsolutePath().toString());
        return episode.getId();
    }
}