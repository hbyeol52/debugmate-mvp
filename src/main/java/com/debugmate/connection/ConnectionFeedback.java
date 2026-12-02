package com.debugmate.connection;

import com.debugmate.user.UserAccount;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "connection_feedback", uniqueConstraints = @UniqueConstraint(columnNames = {"room_id", "author_id", "evaluation"}))
public class ConnectionFeedback {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(optional = false)
    public ConnectionRequest room;
    @ManyToOne(optional = false)
    public UserAccount author;
    @ManyToOne(optional = false)
    public UserAccount subject;
    @Column(nullable = false, length = 2000)
    public String content;
    public boolean evaluation;
    @Column(nullable = false, columnDefinition = "boolean default true")
    public boolean publicReview = true;
    public Integer rating;
    public boolean hidden;
    @Column(nullable = false)
    public LocalDateTime createdAt = LocalDateTime.now();
}
