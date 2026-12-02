package com.debugmate.community;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "community_notices")
public class Notice {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(nullable = false)
    public Long recipientId;
    @Column(nullable = false, length = 250)
    public String message;
    @Column(nullable = false, length = 250)
    public String path;
    @Column(nullable = false)
    public LocalDateTime createdAt = LocalDateTime.now();
    public boolean seen;
}
