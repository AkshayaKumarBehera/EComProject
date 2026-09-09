package com.fashion.commerce.shared.config;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
class EnvironmentDynamicConfigService implements DynamicConfigService {

    private final Environment environment;

    EnvironmentDynamicConfigService(Environment environment) {
        this.environment = environment;
    }

    @Override
    public Optional<String> get(String key) {
        return Optional.ofNullable(environment.getProperty(key));
    }

    @Override
    public String get(String key, String fallback) {
        return environment.getProperty(key, fallback);
    }

    @Override
    public int getInt(String key, int fallback) {
        return environment.getProperty(key, Integer.class, fallback);
    }

    @Override
    public boolean getBoolean(String key, boolean fallback) {
        return environment.getProperty(key, Boolean.class, fallback);
    }
}
