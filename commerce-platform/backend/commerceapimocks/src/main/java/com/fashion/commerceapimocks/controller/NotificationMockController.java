package com.fashion.commerceapimocks.controller;

import com.fashion.commerceapimocks.repository.NotificationMockDataProvider;
import com.fashion.commerceapimocks.service.MockCorrelation;
import com.fashion.commerceapimocks.service.MockResponseBuilder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * A notification provider.
 *
 * <p>The one mock here whose contract is proposed rather than transcribed: no
 * provider is contracted and {@code NotificationSender} has only a logging
 * implementation, so there is no adapter to match against. See
 * {@code NotificationMockDataProvider}.
 */
@RestController
@Tag(name = "Notification mocks", description = "Email/SMS provider stand-in")
class NotificationMockController {

    private final MockResponseBuilder responses;
    private final NotificationMockDataProvider data;

    NotificationMockController(MockResponseBuilder responses, NotificationMockDataProvider data) {
        this.responses = responses;
        this.data = data;
    }

    @Operation(summary = "Send a message")
    @PostMapping("/mock/notification/v1/messages")
    ResponseEntity<Object> send(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        return responses.respond(
            MockCorrelation.contextFor("notification", "messages", request),
            () -> data.queued(body));
    }
}
