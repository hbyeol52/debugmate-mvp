package com.debugmate.community;

import com.debugmate.user.UserAccount;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "project_entries")
public class ProjectEntry {
    public enum Kind { MESSAGE, ANNOUNCEMENT, ACTIVITY, REVIEW, EVALUATION }
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(optional = false)
    public Project project;
    @ManyToOne(optional = false)
    public UserAccount author;
    @ManyToOne
    public UserAccount subject;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    public Kind kind;
    @Column(nullable = false, columnDefinition = "boolean default true")
    public boolean publicReview = true;
    public Integer rating;
    public boolean hidden;
    @Column(nullable = false, length = 2000)
    public String content;
    @Column(nullable = false)
    public LocalDateTime createdAt = LocalDateTime.now();
}
