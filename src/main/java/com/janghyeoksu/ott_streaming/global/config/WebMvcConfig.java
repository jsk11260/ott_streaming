package com.janghyeoksu.ott_streaming.global.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Value("${file.hls-dir}")
    private String hlsDir;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String absoluteHlsPath = Paths.get(hlsDir).toAbsolutePath().toUri().toString();

        if (!absoluteHlsPath.endsWith("/")) {
            absoluteHlsPath += "/";
        }
        registry.addResourceHandler("/hls/**")
                .addResourceLocations(absoluteHlsPath);
    }
}