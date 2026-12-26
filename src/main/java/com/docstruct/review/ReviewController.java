package com.docstruct.review;

import com.docstruct.export.ComponentView;
import com.docstruct.storage.SimilarComponent;
import com.docstruct.storage.SimilarComponentService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/** Review queue, approve/correct, and similar components. */
@RestController
public class ReviewController {

    private static final String USER_HEADER = "X-User";
    private static final String DEFAULT_USER = "anonymous";

    private final ReviewService reviewService;
    private final SimilarComponentService similarComponents;

    public ReviewController(ReviewService reviewService, SimilarComponentService similarComponents) {
        this.reviewService = reviewService;
        this.similarComponents = similarComponents;
    }

    @GetMapping("/api/review")
    List<ReviewItem> queue() {
        return reviewService.queue();
    }

    @PostMapping("/api/components/{id}/approve")
    ComponentView approve(@PathVariable UUID id, @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return reviewService.approve(id, user);
    }

    @PutMapping("/api/components/{id}")
    ComponentView correct(@PathVariable UUID id, @Valid @RequestBody ComponentCorrection correction,
            @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return reviewService.correct(id, correction, user);
    }

    @GetMapping("/api/components/{id}/similar")
    List<SimilarComponent> similar(@PathVariable UUID id) {
        return similarComponents.findSimilar(id);
    }
}
