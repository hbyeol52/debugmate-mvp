package com.debugmate.community;

import com.debugmate.user.UserAccount;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "community_posts")
public class BoardPost {
    public enum Category { DEVELOPMENT, FREE, SUGGESTION }
    public enum Topic {
        FRONTEND("프론트엔드"), BACKEND("백엔드"), MOBILE("모바일"), DATA_AI("데이터·AI"),
        DEVOPS("인프라·DevOps"), COLLABORATION("협업·회고");

        private final String label;

        Topic(String label) { this.label = label; }
        public String getLabel() { return label; }
    }
    public enum SuggestionStatus {
        OPEN("접수"), REVIEWING("검토 중"), RESOLVED("처리 완료"), DECLINED("반영 보류");

        private final String label;

        SuggestionStatus(String label) { this.label = label; }
        public String getLabel() { return label; }
    }
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(optional = false)
    public UserAccount author;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    public Category category;
    @Enumerated(EnumType.STRING)
    public Topic topic;
    @Enumerated(EnumType.STRING)
    public SuggestionStatus suggestionStatus;
    @Column(length = 2000)
    public String adminReply;
    @Column(nullable = false, length = 120)
    public String title;
    @Column(nullable = false, length = 5000)
    public String content;
    @Column(nullable = false)
    public LocalDateTime createdAt = LocalDateTime.now();
    public boolean hidden;
}
