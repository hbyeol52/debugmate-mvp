package com.debugmate.community;

import jakarta.persistence.*;

@Entity
@Table(name = "project_reads", uniqueConstraints = @UniqueConstraint(columnNames = {"project_id", "reader_id"}))
public class ProjectRead {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(name = "project_id", nullable = false)
    public Long projectId;
    @Column(name = "reader_id", nullable = false)
    public Long readerId;
    public long throughId;
}
