package com.fashion.commerceapimocks.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Server settings surfaced by the mock-status endpoint. */
@ConfigurationProperties(prefix = "server")
public class MockServerProperties {

    private int port = 9090;

    public int getPort() { return port; }
    public void setPort(int port) { this.port = port; }
}
