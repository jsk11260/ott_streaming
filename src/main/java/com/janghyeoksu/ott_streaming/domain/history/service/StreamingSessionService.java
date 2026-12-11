package com.janghyeoksu.ott_streaming.domain.history.service;

import com.janghyeoksu.ott_streaming.domain.episode.entity.Episode;
import com.janghyeoksu.ott_streaming.domain.episode.repository.EpisodeRepository;
import com.janghyeoksu.ott_streaming.domain.history.entity.WatchHistory;
import com.janghyeoksu.ott_streaming.domain.history.repository.WatchHistoryRepository;
import com.janghyeoksu.ott_streaming.domain.user.entity.User;
import com.janghyeoksu.ott_streaming.domain.user.repository.UserRepository;
import com.janghyeoksu.ott_streaming.global.error.BusinessException;
import com.janghyeoksu.ott_streaming.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class StreamingSessionService {

    private final StringRedisTemplate redisTemplate;
    private final UserRepository userRepository;
    private final EpisodeRepository episodeRepository;
    private final WatchHistoryRepository watchHistoryRepository;

    private static final String SESSION_KEY_PREFIX = "stream:sessions:";
    private static final String PROGRESS_KEY_PREFIX = "watch:progress:";
    private static final String DIRTY_KEYS_SET = "watch:dirty_keys";
    private static final long SESSION_TIMEOUT_MS = 30_000; // 30초간 heartbeat 없으면 세션 만료

    // 1. 스트리밍 시작 및 동시 접속 기기 수 검증
    public String startStreaming(Long userId, Long episodeId, String deviceId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        Episode episode = episodeRepository.findById(episodeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.EPISODE_NOT_FOUND));

        // FREE 이용권 시청 차단 검증 추가
        if (user.getPlanType() == User.PlanType.FREE) {
            throw new BusinessException(ErrorCode.SUBSCRIPTION_REQUIRED);
        }

        String sessionKey = SESSION_KEY_PREFIX + userId;
        long now = System.currentTimeMillis();

        // 만료된(30초 이상 응답 없는) 기존 기기 세션 정리
        redisTemplate.opsForZSet().removeRangeByScore(sessionKey, 0, now - SESSION_TIMEOUT_MS);

        // 현재 접속 중인 기기 수 확인 (이미 접속 중인 내 기기는 제외하고 카운트)
        Double existingScore = redisTemplate.opsForZSet().score(sessionKey, deviceId);
        Long activeCount = redisTemplate.opsForZSet().zCard(sessionKey);

        if (existingScore == null && activeCount != null && activeCount >= user.getPlanType().getMaxConcurrentStreams()) {
            throw new BusinessException(ErrorCode.CONCURRENT_LIMIT_EXCEEDED);
        }

        // 현재 기기 세션 등록 및 만료 시간 갱신
        redisTemplate.opsForZSet().add(sessionKey, deviceId, now);
        redisTemplate.expire(sessionKey, Duration.ofMinutes(5));

        return episode.getHlsPlaylistUrl();
    }

    // 2. 시청 중 Heartbeat (세션 연장 + Redis에 시청 위치 초고속 저장)
    public void heartbeat(Long userId, Long episodeId, String deviceId, int currentSeconds) {
        String sessionKey = SESSION_KEY_PREFIX + userId;
        long now = System.currentTimeMillis();

        // 동시 접속 세션 시간 연장
        redisTemplate.opsForZSet().add(sessionKey, deviceId, now);
        redisTemplate.expire(sessionKey, Duration.ofMinutes(5));

        // 시청 위치를 DB가 아닌 Redis에 즉시 저장 (Write-Back)
        String progressKey = PROGRESS_KEY_PREFIX + userId + ":" + episodeId;
        redisTemplate.opsForValue().set(progressKey, String.valueOf(currentSeconds), Duration.ofHours(24));

        // 나중에 DB에 반영할 대상 목록(Dirty Set)에 기록
        redisTemplate.opsForSet().add(DIRTY_KEYS_SET, userId + ":" + episodeId);
    }

    // 3. 시청 종료 시 세션 즉시 반납
    public void stopStreaming(Long userId, String deviceId) {
        redisTemplate.opsForZSet().remove(SESSION_KEY_PREFIX + userId, deviceId);
    }

    // 4. 이어보기 마지막 위치 조회 (Redis 우선 조회 -> 없으면 DB 조회)
    public int getLastWatchedSeconds(Long userId, Long episodeId) {
        String val = redisTemplate.opsForValue().get(PROGRESS_KEY_PREFIX + userId + ":" + episodeId);
        if (val != null) {
            return Integer.parseInt(val);
        }
        return watchHistoryRepository.findByUserIdAndEpisodeId(userId, episodeId)
                .map(WatchHistory::getLastWatchedSeconds)
                .orElse(0);
    }

    // 5. [Write-Back 배치] 1분마다 Redis에 쌓인 시청 이력을 MySQL에 일괄 동기화
    @Scheduled(fixedDelay = 60_000)
    @Transactional
    public void syncWatchHistoryToDb() {
        Set<String> dirtyKeys = redisTemplate.opsForSet().members(DIRTY_KEYS_SET);
        if (dirtyKeys == null || dirtyKeys.isEmpty()) return;

        for (String key : dirtyKeys) {
            String[] parts = key.split(":");
            Long userId = Long.parseLong(parts[0]);
            Long episodeId = Long.parseLong(parts[1]);

            String secondsStr = redisTemplate.opsForValue().get(PROGRESS_KEY_PREFIX + key);
            if (secondsStr == null) continue;

            int seconds = Integer.parseInt(secondsStr);
            watchHistoryRepository.findByUserIdAndEpisodeId(userId, episodeId)
                    .ifPresentOrElse(
                            history -> history.updateProgress(seconds, false),
                            () -> {
                                User user = userRepository.getReferenceById(userId);
                                Episode episode = episodeRepository.getReferenceById(episodeId);
                                watchHistoryRepository.save(WatchHistory.builder()
                                        .user(user)
                                        .episode(episode)
                                        .lastWatchedSeconds(seconds)
                                        .build());
                            }
                    );
            // DB 반영 완료 후 Dirty Set에서 제거
            redisTemplate.opsForSet().remove(DIRTY_KEYS_SET, key);
        }
        log.info("Redis -> MySQL 시청 이력 동기화 완료 ({}건)", dirtyKeys.size());
    }

    // 이용권 해지 시 해당 유저의 모든 활성 스트리밍 세션 즉시 종료
    public void terminateAllSessions(Long userId) {
        redisTemplate.delete(SESSION_KEY_PREFIX + userId);
    }
}
