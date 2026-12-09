package com.debugmate.errorcase;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ErrorReplyRepository extends JpaRepository<ErrorReply, Long> {
    @EntityGraph(attributePaths = "author")
    List<ErrorReply> findByErrorCaseIdOrderByIdAsc(Long errorCaseId);
}
