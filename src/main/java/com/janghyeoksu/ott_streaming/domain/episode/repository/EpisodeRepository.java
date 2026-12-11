package com.janghyeoksu.ott_streaming.domain.episode.repository;

import com.janghyeoksu.ott_streaming.domain.episode.entity.Episode;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface EpisodeRepository extends JpaRepository<Episode, Long> {
    List<Episode> findAllByContentIdOrderByEpisodeNumberAsc(Long contentId);
    void deleteAllByContentId(Long contentId);
}