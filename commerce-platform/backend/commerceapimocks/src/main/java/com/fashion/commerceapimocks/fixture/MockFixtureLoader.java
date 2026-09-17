package com.fashion.commerceapimocks.fixture;

import com.fashion.commerceapimocks.exception.MockConfigurationException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Loads a mock response's <em>shape</em> from {@code mock-data/} and fills in
 * the parts that have to be derived from the request.
 *
 * <p>The split is the point. A provider's JSON file owns what the body looks
 * like — field names, nesting, the values a real provider would send — and can
 * be edited by anyone reading the provider's API docs, without touching Java.
 * The {@code values} passed in own what cannot be static: ids derived from the
 * request so the same call always produces the same answer.
 *
 * <p>Fixtures are classpath-only and cached. A request can never select a file,
 * and an operator cannot turn this process into an arbitrary filesystem reader.
 */
@Component
public class MockFixtureLoader {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{(\\w+)}}");
    private static final Pattern SAFE_NAME = Pattern.compile("[a-z0-9-]+");

    private final ObjectMapper json;
    /** Classpath fixtures never change at runtime, so they are read once. */
    private final Map<String, String> classpathCache = new ConcurrentHashMap<>();

    MockFixtureLoader(ObjectMapper json) {
        this.json = json;
    }

    /**
     * @param integration the folder under {@code mock-data/}
     * @param fixture the file name without {@code .json}
     * @param values substituted into {@code {{placeholder}}} tokens. Numbers stay
     *               numbers because substitution happens on the raw text before
     *               parsing — so {@code "amount": {{amount}}} yields a JSON
     *               number, and {@code "id": "{{id}}"} a string.
     */
    public Map<String, Object> load(String integration, String fixture, Map<String, Object> values) {
        String template = read(integration, fixture);
        String filled = substitute(template, values, integration + "/" + fixture);
        try {
            return json.readValue(filled, new TypeReference<LinkedHashMap<String, Object>>() {});
        } catch (IOException e) {
            throw new MockConfigurationException(
                "Fixture %s/%s is not valid JSON after substitution: %s"
                    .formatted(integration, fixture, e.getMessage()));
        }
    }

    /** For a fixture with nothing to fill in. */
    public Map<String, Object> load(String integration, String fixture) {
        return load(integration, fixture, Map.of());
    }

    private String read(String integration, String fixture) {
        if (!SAFE_NAME.matcher(integration).matches() || !SAFE_NAME.matcher(fixture).matches()) {
            throw new MockConfigurationException("Fixture names may contain only lowercase letters, digits, and hyphens");
        }
        String relative = "mock-data/%s/%s.json".formatted(integration, fixture);

        return classpathCache.computeIfAbsent(relative, path -> {
            ClassPathResource resource = new ClassPathResource(path);
            if (!resource.exists()) {
                throw new MockConfigurationException("No fixture at " + path
                    + " — add it under src/main/resources/mock-data/");
            }
            try (var stream = resource.getInputStream()) {
                return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new MockConfigurationException("Cannot read fixture " + path + ": " + e);
            }
        });
    }

    /**
     * Fails on a placeholder nobody supplied rather than leaving
     * {@code {{shipmentId}}} in the response — a body that parses but silently
     * does not match the contract is the worst outcome here, because the caller
     * reads it as the provider's real answer.
     */
    private String substitute(String template, Map<String, Object> values, String fixtureName) {
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            String key = matcher.group(1);
            if (!values.containsKey(key)) {
                throw new MockConfigurationException(
                    "Fixture %s uses {{%s}} but no value was supplied for it".formatted(fixtureName, key));
            }
            Object value = values.get(key);
            boolean quoted = insideJsonString(template, matcher.start());
            matcher.appendReplacement(out, Matcher.quoteReplacement(render(value, quoted, fixtureName, key)));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    /**
     * A fixture owns whether a value is a JSON string (quoted token) or a JSON
     * value (unquoted token). Encode the dynamic part either way: request data
     * can legitimately contain quotes, backslashes, or line breaks.
     */
    private String render(Object value, boolean quoted, String fixtureName, String key) {
        try {
            if (!quoted) return json.writeValueAsString(value);

            // Keep the fixture's surrounding quotes and insert only the escaped
            // string content between them.
            String encoded = json.writeValueAsString(String.valueOf(value));
            return encoded.substring(1, encoded.length() - 1);
        } catch (JsonProcessingException e) {
            throw new MockConfigurationException(
                "Cannot encode value for {{%s}} in fixture %s: %s"
                    .formatted(key, fixtureName, e.getMessage()));
        }
    }

    /** Whether an offset falls inside a JSON string, accounting for escaped quotes. */
    private static boolean insideJsonString(String text, int offset) {
        boolean quoted = false;
        boolean escaped = false;
        for (int index = 0; index < offset; index++) {
            char character = text.charAt(index);
            if (escaped) {
                escaped = false;
            } else if (character == '\\') {
                escaped = true;
            } else if (character == '"') {
                quoted = !quoted;
            }
        }
        return quoted;
    }
}
