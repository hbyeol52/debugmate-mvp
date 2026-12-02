package com.debugmate.connection;

import com.debugmate.user.UserAccount;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "chat_messages")
public class ChatMessage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false) private ConnectionRequest room;
    @ManyToOne(optional = false) private UserAccount sender;
    @Column(nullable = false, length = 1000) private String content;
    @Column(nullable = false) private LocalDateTime createdAt;
    @PrePersist void onCreate() { createdAt = LocalDateTime.now(); }
    private LocalDateTime readAt;
    @Column(length = 180)
    private String attachmentName;

    public LocalDateTime getReadAt() { return readAt; }
    public String getAttachmentName() { return attachmentName; }
    public void setAttachmentName(String value) { attachmentName = value; }
    public Long getId() { return id; }
    public ConnectionRequest getRoom() { return room; }
    public void setRoom(ConnectionRequest room) { this.room = room; }
    public UserAccount getSender() { return sender; }
    public void setSender(UserAccount sender) { this.sender = sender; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
