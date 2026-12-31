package com.prreview.repository;

import com.prreview.entity.ReviewRun;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReviewRunRepository extends JpaRepository<ReviewRun, Long> {

    List<ReviewRun> findTop20ByOrderByCreatedAtDesc();

    List<ReviewRun> findByRepoFullNameAndPrNumberOrderByCreatedAtDesc(String repoFullName, long prNumber);
}

