package com.janghyeoksu.ott_streaming.domain.content.repository;

import com.janghyeoksu.ott_streaming.domain.content.entity.Content;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContentRepository extends JpaRepository<Content, Long> {
}
