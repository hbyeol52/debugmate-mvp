package com.debugmate.community;

import com.debugmate.user.UserAccount;
import jakarta.persistence.*;
import java.util.*;
import java.util.concurrent.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
@Transactional
public class CommunitySignals {
    @PersistenceContext private EntityManager db;
    private final Map<Long, Set<SseEmitter>> listeners = new ConcurrentHashMap<>();

    public boolean followsProject(Long follower, Long id) {
        return !follows(follower, Follow.Target.PROJECT, id).isEmpty();
    }

    public boolean followsDeveloper(Long follower, Long id) {
        return !follows(follower, Follow.Target.DEVELOPER, id).isEmpty();
    }

    public boolean hearted(Long follower, Long id) {
        return !follows(follower, Follow.Target.HEART, id).isEmpty();
    }

    public long hearts(Long id) {
        return db.createQuery("select count(f) from Follow f where f.targetType = :type and f.targetId = :id", Long.class)
                .setParameter("type", Follow.Target.HEART).setParameter("id", id).getSingleResult();
    }

    void follow(Long follower, Follow.Target type, Long id, boolean following) {
        db.find(UserAccount.class, follower, LockModeType.PESSIMISTIC_WRITE);
        List<Follow> existing = follows(follower, type, id);
        if (!following) {
            existing.forEach(db::remove);
        } else if (existing.isEmpty()) {
            Follow f = new Follow();
            f.followerId = follower;
            f.targetType = type;
            f.targetId = id;
            db.persist(f);
        }
    }

    private List<Follow> follows(Long follower, Follow.Target type, Long id) {
        return db.createQuery("""
                select f from Follow f where f.followerId = :follower and f.targetType = :type and f.targetId = :id
                """, Follow.class).setParameter("follower", follower).setParameter("type", type).setParameter("id", id).getResultList();
    }

    public void notify(Long recipient, String message, String path) {
        Notice n = new Notice();
        n.recipientId = recipient;
        n.message = message;
        n.path = path;
        db.persist(n);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() {
                listeners.getOrDefault(recipient, Set.of()).forEach(emitter -> send(recipient, emitter, "notice", n.id.toString()));
            }
        });
    }

    void developerActivity(Long developer, String message, String path) {
        notifyFollowers(Follow.Target.DEVELOPER, developer, message, path);
    }

    void projectActivity(Project p, String message) {
        notifyFollowers(Follow.Target.PROJECT, p.id, message, "/projects/" + p.id);
    }

    void projectMessage(Project p, Long sender, List<ProjectApplication> applications) {
        Set<Long> recipients = new HashSet<>();
        recipients.add(p.owner.getId());
        applications.stream().filter(a -> a.status == ProjectApplication.Status.ACCEPTED)
                .map(a -> a.applicant.getId()).forEach(recipients::add);
        recipients.remove(sender);
        recipients.forEach(id -> {
            notify(id, p.title + "에 새 메시지가 있습니다.", "/projects/" + p.id + "?projectChat=" + p.id);
            chatChanged(id, "project-" + p.id);
        });
    }

    private void notifyFollowers(Follow.Target type, Long target, String message, String path) {
        db.createQuery("select f.followerId from Follow f where f.targetType = :type and f.targetId = :id", Long.class)
                .setParameter("type", type).setParameter("id", target).getResultList()
                .forEach(id -> notify(id, message, path));
    }

    public void chatChanged(Long recipient, String room) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() {
                listeners.getOrDefault(recipient, Set.of()).forEach(emitter -> send(recipient, emitter, "chat", room));
            }
        });
    }

    SseEmitter subscribe(Long id) {
        SseEmitter emitter = new SseEmitter(45_000L);
        listeners.compute(id, (key, current) -> {
            Set<SseEmitter> set = current == null ? ConcurrentHashMap.newKeySet() : current;
            set.add(emitter);
            return set;
        });
        Runnable remove = () -> unsubscribe(id, emitter);
        emitter.onCompletion(remove);
        emitter.onTimeout(remove);
        emitter.onError(error -> remove.run());
        send(id, emitter, "notice", "0");
        return emitter;
    }

    private void unsubscribe(Long id, SseEmitter emitter) {
        listeners.computeIfPresent(id, (key, set) -> {
            set.remove(emitter);
            return set.isEmpty() ? null : set;
        });
    }

    private void send(Long recipient, SseEmitter emitter, String event, String data) {
        try {
            emitter.send(SseEmitter.event().name(event).data(data));
        } catch (java.io.IOException | IllegalStateException error) {
            // Tomcat handles the failed stream. Completing it here can redispatch an already-failed AsyncContext.
            unsubscribe(recipient, emitter);
        }
    }
}
