package com.debugmate.errorcase;

import com.debugmate.user.UserAccount;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "error_replies")
public class ErrorReply {
    public static final int MAX_LENGTH = 1000;

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private ErrorCase errorCase;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private UserAccount author;

    @Column(nullable = false, length = MAX_LENGTH)
    private String content;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected ErrorReply() {}

    ErrorReply(ErrorCase errorCase, UserAccount author, String content) {
        this.errorCase = errorCase;
        this.author = author;
        this.content = content;
        this.createdAt = LocalDateTime.now();
    }

    public String getAuthorName() { return author.getDisplayName(); }
    public String getContent() { return content; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
