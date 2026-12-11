package com.janghyeoksu.ott_streaming.domain.episode.service;

import com.janghyeoksu.ott_streaming.domain.episode.entity.Episode;
import com.janghyeoksu.ott_streaming.domain.episode.repository.EpisodeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Slf4j
@Service
@RequiredArgsConstructor
public class VideoEncodingService {

    private final EpisodeRepository episodeRepository;

    @Value("${file.hls-dir}")
    private String hlsDir;

    @Async("videoEncodingExecutor")
    @Transactional
    public void encodeToHls(Long episodeId, String originalFilePath) {
        Episode episode = episodeRepository.findById(episodeId)
                .orElseThrow(() -> new IllegalArgumentException("에피소드를 찾을 수 없습니다."));

        try {
            Path outputDir = Paths.get(hlsDir, String.valueOf(episodeId));
            Files.createDirectories(outputDir);

            String m3u8Path = outputDir.resolve("playlist.m3u8").toString();
            String segmentPattern = outputDir.resolve("segment_%03d.ts").toString();

            // FFmpeg 명령어 구성 (10초 단위 분할, 재인코딩 없이 빠른 복사 또는 H.264 변환)
            ProcessBuilder pb = new ProcessBuilder(
                    "ffmpeg", "-i", originalFilePath,
                    "-c:v", "libx264", "-c:a", "aac",
                    "-hls_time", "10",
                    "-hls_list_size", "0",
                    "-hls_segment_filename", segmentPattern,
                    m3u8Path
            );
            pb.redirectErrorStream(true);
            Process process = pb.start();

            // 프로세스 출력 로그 소비 (버퍼 블로킹 방지)
            process.getInputStream().transferTo(java.io.OutputStream.nullOutputStream());
            int exitCode = process.waitFor();

            if (exitCode == 0) {
                String publicUrl = "/hls/" + episodeId + "/playlist.m3u8";
                episode.completeEncoding(publicUrl);
                log.info("HLS 인코딩 완료 - Episode ID: {}, URL: {}", episodeId, publicUrl);
            } else {
                episode.failEncoding();
                log.error("FFmpeg 실행 실패 - Exit Code: {}", exitCode);
            }
        } catch (Exception e) {
            episode.failEncoding();
            log.error("인코딩 중 예외 발생", e);
        }
    }
}
