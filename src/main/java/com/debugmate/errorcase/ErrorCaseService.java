package com.debugmate.errorcase;

import com.debugmate.user.UserAccount;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class ErrorCaseService {
    private final ErrorCaseRepository repository;
    private final ErrorReplyRepository replies;

    public ErrorCaseService(ErrorCaseRepository repository, ErrorReplyRepository replies) {
        this.repository = repository;
        this.replies = replies;
    }

    public List<ErrorReply> findReplies(Long id) {
        return replies.findByErrorCaseIdOrderByIdAsc(id);
    }

    @Transactional
    public void addReply(Long id, UserAccount author, String content) {
        replies.save(new ErrorReply(find(id), author, content));
    }

    public List<ErrorCase> findAll(String query) {
        if (query == null || query.isBlank()) return repository.findAllByOrderByCreatedAtDesc();
        return repository.findByTitleContainingIgnoreCaseOrderByCreatedAtDesc(query);
    }
    public ErrorCase find(Long id) { return repository.findById(id).orElseThrow(); }
    @Transactional
    public ErrorCase save(ErrorCase errorCase, Long authorId) {
        errorCase.setAuthorId(authorId);
        return repository.save(errorCase);
    }

    @Transactional
    public void updateStatus(Long id, ErrorStatus status, Long userId) {
        ErrorCase errorCase = find(id);
        if (!errorCase.isAuthoredBy(userId)) {
            throw new AccessDeniedException("게시자만 해결 상태를 변경할 수 있습니다.");
        }
        errorCase.setStatus(status);
    }
    @Transactional public void delete(Long id) { repository.delete(find(id)); }
    public long countAll() { return repository.count(); }
    public long countResolved() { return repository.countByStatus(ErrorStatus.RESOLVED); }
    public long countReviewRequired() { return repository.countByStatus(ErrorStatus.REVIEW_REQUIRED); }
}
