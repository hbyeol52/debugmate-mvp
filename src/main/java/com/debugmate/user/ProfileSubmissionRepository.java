package com.debugmate.user;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ProfileSubmissionRepository extends JpaRepository<ProfileSubmission, Long> {
    List<ProfileSubmission> findByStatusOrderBySubmittedAtAsc(ProfileReviewStatus status);
    Optional<ProfileSubmission> findFirstByUserIdAndStatusOrderBySubmittedAtDesc(Long userId, ProfileReviewStatus status);
    Optional<ProfileSubmission> findFirstByUserIdOrderBySubmittedAtDesc(Long userId);
}
