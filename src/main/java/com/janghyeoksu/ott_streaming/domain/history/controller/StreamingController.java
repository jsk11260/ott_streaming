package com.janghyeoksu.ott_streaming.domain.history.controller;

import com.janghyeoksu.ott_streaming.domain.history.service.StreamingSessionService;
import com.janghyeoksu.ott_streaming.global.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/streaming")
@RequiredArgsConstructor
public class StreamingController {

    private final StreamingSessionService streamingSessionService;

    @PostMapping("/{episodeId}/play")
    public ApiResponse<Map<String, Object>> play(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long episodeId,
            @RequestParam String deviceId) {
        String streamUrl = streamingSessionService.startStreaming(userId, episodeId, deviceId);
        int lastSeconds = streamingSessionService.getLastWatchedSeconds(userId, episodeId);
        return ApiResponse.ok(Map.of(
                "streamUrl", streamUrl,
                "lastWatchedSeconds", lastSeconds
        ));
    }

    @PostMapping("/{episodeId}/heartbeat")
    public ApiResponse<Void> heartbeat(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long episodeId,
            @RequestParam String deviceId,
            @RequestParam int seconds) {
        streamingSessionService.heartbeat(userId, episodeId, deviceId, seconds);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{episodeId}/stop")
    public ApiResponse<Void> stop(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long episodeId,
            @RequestParam String deviceId) {
        streamingSessionService.stopStreaming(userId, deviceId);
        return ApiResponse.ok(null);
    }
}
