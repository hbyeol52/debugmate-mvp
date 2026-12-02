package com.debugmate.community;

import jakarta.persistence.*;

@Entity
@Table(name = "community_follows", uniqueConstraints = @UniqueConstraint(columnNames = {"follower_id", "target_type", "target_id"}))
public class Follow {
    public enum Target { DEVELOPER, PROJECT, HEART }
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(name = "follower_id", nullable = false)
    public Long followerId;
    @Enumerated(EnumType.STRING) @Column(name = "target_type", nullable = false)
    public Target targetType;
    @Column(name = "target_id", nullable = false)
    public Long targetId;
}
