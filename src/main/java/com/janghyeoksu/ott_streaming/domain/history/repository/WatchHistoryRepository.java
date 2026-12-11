package com.janghyeoksu.ott_streaming.domain.history.repository;

import com.janghyeoksu.ott_streaming.domain.history.entity.WatchHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface WatchHistoryRepository extends JpaRepository<WatchHistory, Long> {
    Optional<WatchHistory> findByUserIdAndEpisodeId(Long userId, Long episodeId);
}
