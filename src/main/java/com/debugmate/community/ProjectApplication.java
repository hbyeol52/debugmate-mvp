package com.debugmate.community;

import com.debugmate.user.UserAccount;
import jakarta.persistence.*;

@Entity
@Table(name = "project_applications", uniqueConstraints = @UniqueConstraint(columnNames = {"project_id", "applicant_id"}))
public class ProjectApplication {
    public enum Status { PENDING, ACCEPTED, REJECTED, REMOVED }
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @ManyToOne(optional = false)
    public Project project;
    @ManyToOne(optional = false)
    public UserAccount applicant;
    @Column(length = 1000)
    public String introduction;
    @Column(length = 1000)
    public String motivation;
    @Column(length = 300)
    public String skills;
    @Column(length = 500)
    public String portfolio;
    @Column(length = 60)
    public String memberRole;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    public Status status = Status.PENDING;
}
