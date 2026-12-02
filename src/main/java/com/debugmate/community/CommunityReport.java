package com.debugmate.community;

import com.debugmate.user.UserAccount;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "community_reports", uniqueConstraints = @UniqueConstraint(columnNames = {"reporter_id", "target_type", "target_id"}))
public class CommunityReport {
    public enum Target { PROJECT, POST, COMMENT, PROJECT_REVIEW, CONNECTION_REVIEW }
    public enum Resolution { OPEN, DISMISSED, HIDDEN, STOPPED }
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(optional = false)
    public UserAccount reporter;
    @Enumerated(EnumType.STRING) @Column(name = "target_type", nullable = false)
    public Target targetType;
    @Column(name = "target_id", nullable = false)
    public Long targetId;
    @Column(nullable = false, length = 1000)
    public String reason;
    @Column(nullable = false, length = 180)
    public String targetTitle;
    @Column(nullable = false, length = 120)
    public String targetPath;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    public Resolution resolution = Resolution.OPEN;
    @Column(nullable = false)
    public LocalDateTime createdAt = LocalDateTime.now();
}
