package com.debugmate.community;

import com.debugmate.user.UserAccount;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "community_projects")
public class Project {
    public enum Kind { PROJECT, STUDY, MENTORING_CLUB }
    public enum Mode { ONLINE, OFFLINE, HYBRID }
    public enum State { RECRUITING, CLOSED, ACTIVE, COMPLETED, STOPPED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(optional = false)
    public UserAccount owner;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    public Kind kind;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    public Mode mode;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    public State state = State.RECRUITING;
    @Column(nullable = false, length = 100)
    public String title;
    @Column(nullable = false, length = 200)
    public String summary;
    @Column(nullable = false, length = 100)
    public String field;
    @Column(nullable = false, length = 300)
    public String stack;
    @Column(nullable = false, length = 2000)
    public String purpose;
    @Column(nullable = false, length = 1000)
    public String outcome;
    public LocalDate recruitFrom;
    public LocalDate recruitUntil;
    public LocalDate activityFrom;
    public LocalDate activityUntil;
    public int capacity;
    public boolean hidden;
    public LocalDateTime completedAt;
}
