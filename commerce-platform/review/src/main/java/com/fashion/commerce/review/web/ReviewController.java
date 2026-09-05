package com.fashion.commerce.review.web;

import com.fashion.commerce.review.api.*;
import com.fashion.commerce.shared.security.CurrentCustomer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Reading reviews is public; writing one requires a delivered purchase. */
@RestController
class ReviewController {

    private final ReviewService reviews;

    ReviewController(ReviewService reviews) { this.reviews = reviews; }

    record WriteRequest(@NotBlank String productCode, UUID variantId,
                        @Min(1) @Max(5) int rating,
                        @Size(max = 200) String title,
                        @Size(max = 4000) String body,
                        String fitFeedback) {}

    record VoteRequest(boolean helpful) {}

    @GetMapping("/storefront/v1/products/{code}/reviews")
    List<ReviewView> published(@PathVariable String code) {
        return reviews.publishedFor(code);
    }

    @GetMapping("/storefront/v1/products/{code}/rating")
    RatingSummary summary(@PathVariable String code) {
        return reviews.summaryFor(code);
    }

    @PostMapping("/account/reviews")
    ReviewView write(@Valid @RequestBody WriteRequest request) {
        return reviews.write(new ReviewCommand(request.productCode(), request.variantId(),
            request.rating(), request.title(), request.body(), request.fitFeedback()),
            CurrentCustomer.require());
    }

    @GetMapping("/account/reviews")
    List<ReviewView> mine() {
        return reviews.writtenBy(CurrentCustomer.require());
    }

    @PostMapping("/account/reviews/{id}/vote")
    void vote(@PathVariable UUID id, @RequestBody VoteRequest request) {
        reviews.markHelpful(id, CurrentCustomer.require(), request.helpful());
    }
}
