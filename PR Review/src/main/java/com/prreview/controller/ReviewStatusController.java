package com.prreview.controller;

import com.prreview.entity.ReviewRun;
import com.prreview.repository.ReviewRunRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Lets you inspect the status of background review jobs (handy for demos/debugging). */
@RestController
public class ReviewStatusController {

    private final ReviewRunRepository reviewRunRepository;

    public ReviewStatusController(ReviewRunRepository reviewRunRepository) {
        this.reviewRunRepository = reviewRunRepository;
    }

    @GetMapping("/api/review-runs")
    public List<ReviewRun> recent() {
        return reviewRunRepository.findTop20ByOrderByCreatedAtDesc();
    }

    @GetMapping("/api/review-runs/{id}")
    public ReviewRun byId(@PathVariable Long id) {
        return reviewRunRepository.findById(id).orElse(null);
    }
}

