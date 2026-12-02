package com.debugmate.connection;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConnectionRequestRepository extends JpaRepository<ConnectionRequest, Long> {
    Optional<ConnectionRequest> findFirstByRequesterIdAndRecipientIdAndTypeOrderByCreatedAtDesc(Long requesterId, Long recipientId, ConnectionType type);
    List<ConnectionRequest> findByRecipientIdOrderByCreatedAtDesc(Long recipientId);
    @Query("select r from ConnectionRequest r where r.status = com.debugmate.connection.ConnectionStatus.ACCEPTED and (r.requester.id = :userId or r.recipient.id = :userId) order by r.createdAt desc")
    List<ConnectionRequest> findAcceptedForUser(@Param("userId") Long userId);
}
