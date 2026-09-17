package com.fashion.commerceapimocks.controller;

import com.fashion.commerceapimocks.configuration.MockProperties;
import com.fashion.commerceapimocks.scenario.MockScenario;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What this server is and how it is currently configured to behave.
 *
 * <p>Worth having because the commonest confusion with a mock server is not
 * knowing which scenario is active: a test that "fails for no reason" is
 * usually one hitting an integration someone left pinned to SERVER_ERROR.
 */
@RestController
@RequestMapping("/mock-api")
@Tag(name = "Mock server", description = "Status and scenario introspection")
class MockStatusController {

    private final MockProperties properties;
    private final String port;
    private final String version;

    MockStatusController(MockProperties properties,
                         @Value("${server.port:9090}") String port,
                         @Value("${mock.version:1.0.0}") String version) {
        this.properties = properties;
        this.port = port;
        this.version = version;
    }

    @Operation(summary = "Server status")
    @GetMapping("/status")
    Map<String, Object> status() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("application", "commerceapimocks");
        body.put("status", properties.isEnabled() ? "UP" : "DISABLED");
        body.put("version", version);
        body.put("port", Integer.parseInt(port));
        body.put("requestScenarioOverrideAllowed", properties.isAllowRequestScenarioOverride());
        return body;
    }

    @Operation(summary = "Supported scenarios and what each integration is currently set to")
    @GetMapping("/scenarios")
    Map<String, Object> scenarios() {
        Map<String, Object> active = new LinkedHashMap<>();
        List.of("payment", "logistics", "vendor", "notification").forEach(integration -> {
            Map<String, Object> current = new LinkedHashMap<>();
            current.put("scenario", properties.scenarioFor(integration));
            current.put("delayMs", properties.delayMsFor(integration));
            active.put(integration, current);
        });

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("supported", Arrays.stream(MockScenario.values()).map(Enum::name).toList());
        body.put("defaultScenario", properties.getDefaultScenario());
        body.put("integrations", active);
        body.put("overrideHeader", properties.isAllowRequestScenarioOverride()
            ? "X-Mock-Scenario" : "disabled in this environment");
        return body;
    }
}
