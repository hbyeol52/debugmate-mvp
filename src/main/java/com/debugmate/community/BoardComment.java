package com.debugmate.community;

import com.debugmate.user.UserAccount;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "community_comments")
public class BoardComment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(optional = false)
    public BoardPost post;
    @ManyToOne(optional = false)
    public UserAccount author;
    @Column(nullable = false, length = 1000)
    public String content;
    @Column(nullable = false)
    public LocalDateTime createdAt = LocalDateTime.now();
    public boolean hidden;
}
