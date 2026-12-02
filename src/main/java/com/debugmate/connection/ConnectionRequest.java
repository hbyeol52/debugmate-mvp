package com.debugmate.connection;

import com.debugmate.user.UserAccount;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "connection_requests")
public class ConnectionRequest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false) private UserAccount requester;
    @ManyToOne(optional = false) private UserAccount recipient;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private ConnectionType type;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private ConnectionStatus status = ConnectionStatus.PENDING;
    @Column(length = 500) private String message;
    @Column(nullable = false) private LocalDateTime createdAt;
    @PrePersist void onCreate() { createdAt = LocalDateTime.now(); }
    private LocalDateTime scheduledAt;
    private Long scheduleProposerId;
    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean scheduleConfirmed;
    private LocalDateTime completedAt;

    public LocalDateTime getScheduledAt() { return scheduledAt; }
    public void setScheduledAt(LocalDateTime value) { scheduledAt = value; }
    public Long getScheduleProposerId() { return scheduleProposerId; }
    public void setScheduleProposerId(Long value) { scheduleProposerId = value; }
    public boolean isScheduleConfirmed() { return scheduleConfirmed; }
    public void setScheduleConfirmed(boolean value) { scheduleConfirmed = value; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime value) { completedAt = value; }
    public Long getId() { return id; }
    public UserAccount getRequester() { return requester; }
    public void setRequester(UserAccount requester) { this.requester = requester; }
    public UserAccount getRecipient() { return recipient; }
    public void setRecipient(UserAccount recipient) { this.recipient = recipient; }
    public ConnectionType getType() { return type; }
    public void setType(ConnectionType type) { this.type = type; }
    public ConnectionStatus getStatus() { return status; }
    public void setStatus(ConnectionStatus status) { this.status = status; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
