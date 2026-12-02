package com.debugmate.connection;

import jakarta.persistence.*;

@Entity
@Table(name = "chat_attachments")
public class ChatAttachment {
    @Id
    public Long id;
    @MapsId @OneToOne(optional = false, fetch = FetchType.LAZY)
    public ChatMessage message;
    @Column(nullable = false, length = 180)
    public String filename;
    @Lob @Column(nullable = false, columnDefinition = "MEDIUMBLOB")
    public byte[] contents;
}
