package com.productpilot.system;

import com.productpilot.config.AppProperties;
import org.springframework.stereotype.Service;

@Service
public class SystemStatusService {
    private final AppProperties properties;

    public SystemStatusService(AppProperties properties) {
        this.properties = properties;
    }

    public View status() {
        return new View(
                properties.getOpenai().configured() ? "LIVE" : "DEMO",
                properties.getGithub().tokenConfigured() ? "LIVE" : "DEMO",
                "SIMULATOR"
        );
    }

    public record View(String aiMode, String githubMode, String emailMode) {}
}
