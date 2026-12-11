package com.janghyeoksu.ott_streaming.global.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
@EnableAsync
public class AsyncConfig {

    @Bean(name = "videoEncodingExecutor")
    public Executor videoEncodingExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);      // 동시 인코딩 기본 스레드 수
        executor.setMaxPoolSize(4);       // 최대 스레드 수
        executor.setQueueCapacity(10);    // 대기 큐 크기
        executor.setThreadNamePrefix("FFmpeg-Encoder-");
        executor.initialize();
        return executor;
    }
}
