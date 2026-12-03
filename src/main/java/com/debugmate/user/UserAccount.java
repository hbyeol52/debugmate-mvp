package com.debugmate.user;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "users", uniqueConstraints = @UniqueConstraint(columnNames = "email"))
public class UserAccount {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 120)
    private String email;
    @Column(nullable = false)
    private String passwordHash;
    @Column(nullable = false, length = 60)
    private String displayName;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    private UserRole role;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    private ApprovalStatus approvalStatus;
    @Column(columnDefinition = "TEXT")
    private String careerSummary;
    @Column(length = 500)
    private String portfolioUrl;
    @Column(columnDefinition = "TEXT")
    private String techStack;
    @Column(columnDefinition = "TEXT")
    private String interests;
    @Column(columnDefinition = "TEXT")
    private String activityPurposes;
    @Column(length = 30)
    private String careerLevel;
    @Column(nullable = false, columnDefinition = "boolean default true")
    private boolean availableForRequests = true;
    @Column(columnDefinition = "TEXT")
    private String customCss;
    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean profileCompleted = false;
    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean profilePromptShown = false;
    @Column(nullable = false)
    private LocalDateTime createdAt;
    @Column(nullable = false, columnDefinition = "bigint default 0")
    private long tokenVersion = 0;

    @PrePersist void onCreate() { createdAt = LocalDateTime.now(); }
    @Enumerated(EnumType.STRING)
    private ProfileVisibility profileVisibility;

    public ProfileVisibility getProfileVisibility() {
        return profileVisibility == null ? ProfileVisibility.MEMBERS : profileVisibility;
    }

    public void setProfileVisibility(ProfileVisibility visibility) {
        profileVisibility = visibility;
    }

    public boolean isDirectoryVisible() {
        return profileCompleted && role != UserRole.ADMIN && approvalStatus == ApprovalStatus.APPROVED
                && getProfileVisibility() != ProfileVisibility.PRIVATE;
    }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public UserRole getRole() { return role; }
    public void setRole(UserRole role) { this.role = role; }
    public ApprovalStatus getApprovalStatus() { return approvalStatus; }
    public void setApprovalStatus(ApprovalStatus approvalStatus) { this.approvalStatus = approvalStatus; }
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
    public boolean isProfileCompleted() { return profileCompleted; }
    public void setProfileCompleted(boolean profileCompleted) { this.profileCompleted = profileCompleted; }
    public boolean isProfilePromptShown() { return profilePromptShown; }
    public void setProfilePromptShown(boolean profilePromptShown) { this.profilePromptShown = profilePromptShown; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public long getTokenVersion() { return tokenVersion; }
    public void revokeTokens() { tokenVersion++; }
}
