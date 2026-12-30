package com.example.cloud.config;

import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

@ConfigurationProperties("storage")
public record StorageProperties(Path dir, DataSize defaultQuota) {
}
