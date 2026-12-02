package com.debugmate.user;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "profile_submissions")
public class ProfileSubmission {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    private UserAccount user;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    private ProfileReviewStatus status = ProfileReviewStatus.PENDING;
    @Column(nullable = false, length = 60) private String displayName;
    @Column(columnDefinition = "TEXT") private String careerSummary;
    @Column(length = 500) private String portfolioUrl;
    @Column(columnDefinition = "TEXT") private String techStack;
    @Column(columnDefinition = "TEXT") private String interests;
    @Column(columnDefinition = "TEXT") private String activityPurposes;
    @Column(length = 30) private String careerLevel;
    @Column(nullable = false) private boolean availableForRequests;
    @Column(columnDefinition = "TEXT") private String customCss;
    @Column(nullable = false) private LocalDateTime submittedAt;
    private LocalDateTime reviewedAt;

    @PrePersist void onCreate() { submittedAt = LocalDateTime.now(); }
    public Long getId() { return id; }
    public UserAccount getUser() { return user; }
    public void setUser(UserAccount user) { this.user = user; }
    public ProfileReviewStatus getStatus() { return status; }
    public void setStatus(ProfileReviewStatus status) { this.status = status; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getCareerSummary() { return careerSummary; }
    public void setCareerSummary(String careerSummary) { this.careerSummary = careerSummary; }
    public String getPortfolioUrl() { return portfolioUrl; }
    public void setPortfolioUrl(String portfolioUrl) { this.portfolioUrl = portfolioUrl; }
    public String getTechStack() { return techStack; }
    public void setTechStack(String techStack) { this.techStack = techStack; }
    public String getInterests() { return interests; }
    public void setInterests(String interests) { this.interests = interests; }
    public String getActivityPurposes() { return activityPurposes; }
    public void setActivityPurposes(String activityPurposes) { this.activityPurposes = activityPurposes; }
    public String getCareerLevel() { return careerLevel; }
    public void setCareerLevel(String careerLevel) { this.careerLevel = careerLevel; }
    public boolean isAvailableForRequests() { return availableForRequests; }
    public void setAvailableForRequests(boolean availableForRequests) { this.availableForRequests = availableForRequests; }
    public String getCustomCss() { return customCss; }
    public void setCustomCss(String customCss) { this.customCss = customCss; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
}
