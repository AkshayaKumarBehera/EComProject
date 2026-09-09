package com.fashion.commerce.admin.web;

import com.fashion.commerce.review.api.ReviewService;
import com.fashion.commerce.review.api.ReviewView;
import com.fashion.commerce.shared.security.CurrentStaff;
import com.fashion.commerce.user.api.StaffAudit;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The moderation queue.
 *
 * <p>Open to customer service as well as merchandising: reading reviews is how
 * support finds out what is going wrong with a product, and they are the people
 * already reading customer complaints all day.
 */
@RestController
@RequestMapping("/admin/v1/reviews")
class ReviewModerationController {

    private final ReviewService reviews;
    private final StaffAudit audit;

    ReviewModerationController(ReviewService reviews, StaffAudit audit) {
        this.reviews = reviews;
        this.audit = audit;
    }

    record RejectRequest(@NotBlank String note) {}

    @GetMapping("/pending")
    List<ReviewView> pending() {
        return reviews.awaitingModeration();
    }

    @PostMapping("/{id}/approve")
    @Transactional
    ReviewView approve(@PathVariable UUID id) {
        ReviewView view = reviews.approve(id, CurrentStaff.require().email());
        audit.record("REVIEW_APPROVED", "REVIEW", id.toString(),
            Map.of("product", String.valueOf(view.productCode()), "rating", view.rating()));
        return view;
    }

    @PostMapping("/{id}/reject")
    @Transactional
    ReviewView reject(@PathVariable UUID id, @Valid @RequestBody RejectRequest request) {
        ReviewView view = reviews.reject(id, CurrentStaff.require().email(), request.note());
        // The reason is recorded because taking a customer's words down is the
        // kind of decision that gets questioned later.
        audit.record("REVIEW_REJECTED", "REVIEW", id.toString(),
            Map.of("product", String.valueOf(view.productCode()), "note", request.note()));
        return view;
    }
}
