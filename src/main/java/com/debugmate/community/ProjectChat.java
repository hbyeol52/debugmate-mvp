package com.debugmate.community;

import static com.debugmate.community.CommunityAccess.*;
import com.debugmate.user.UserAccount;
import com.debugmate.web.ChatController.Message;
import jakarta.persistence.*;
import java.security.Principal;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@Controller
@Transactional
public class ProjectChat {
    @PersistenceContext private EntityManager db;
    private final CommunityAccess access;
    private final CommunitySignals signals;
    private static final List<ProjectEntry.Kind> CHAT_KINDS = List.of(ProjectEntry.Kind.MESSAGE, ProjectEntry.Kind.ANNOUNCEMENT);

    public ProjectChat(CommunityAccess access, CommunitySignals signals) {
        this.access = access;
        this.signals = signals;
    }

    public record Room(Long id, String title, String state, List<String> members, boolean owner) {}

    public List<Room> rooms(UserAccount user) {
        return db.createQuery("""
                select p from Project p where p.hidden = false and (p.owner.id = :user or exists
                (select a.id from ProjectApplication a where a.project = p and a.applicant.id = :user and a.status = :accepted))
                order by p.id desc
                """, Project.class).setParameter("user", user.getId())
                .setParameter("accepted", ProjectApplication.Status.ACCEPTED).getResultList()
                .stream().map(p -> {
                    var names = new ArrayList<String>();
                    names.add(p.owner.getDisplayName());
                    names.addAll(db.createQuery("""
                            select a.applicant.displayName from ProjectApplication a where a.project.id = :id and a.status = :accepted
                            order by a.id
                            """, String.class).setParameter("id", p.id)
                            .setParameter("accepted", ProjectApplication.Status.ACCEPTED).getResultList());
                    return new Room(p.id, p.title, p.state.name(), names, p.owner.getId().equals(user.getId()));
                }).toList();
    }

    @GetMapping("/projects/{id}/chat")
    @ResponseBody
    List<Message> messages(@PathVariable Long id, Principal principal) {
        UserAccount me = access.member(principal);
        Project project = room(id, me.getId(), LockModeType.NONE);
        Set<Long> members = memberIds(project);
        List<ProjectRead> reads = db.createQuery("select r from ProjectRead r where r.projectId = :id", ProjectRead.class)
                .setParameter("id", id).getResultList();
        return db.createQuery("""
                select e from ProjectEntry e where e.project.id = :id and e.kind in :kinds order by e.id desc
                """, ProjectEntry.class).setParameter("id", id)
                .setParameter("kinds", CHAT_KINDS)
                .setMaxResults(100).getResultList().stream()
                .map(e -> new Message(e.id, e.author.getId(), e.author.getDisplayName(), e.content, e.createdAt,
                        reads.stream().anyMatch(r -> r.readerId.equals(me.getId()) && r.throughId >= e.id),
                        null, e.kind == ProjectEntry.Kind.ANNOUNCEMENT,
                        (int) reads.stream().filter(r -> members.contains(r.readerId) && !r.readerId.equals(e.author.getId())
                                && r.throughId >= e.id).count()))
                .sorted(Comparator.comparing(Message::id)).toList();
    }

    @PostMapping("/projects/{id}/chat/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void read(@PathVariable Long id, @RequestParam Long through, Principal principal) {
        Long me = access.member(principal).getId();
        Project project = room(id, me, LockModeType.PESSIMISTIC_WRITE);
        ProjectEntry last = found(db.find(ProjectEntry.class, through));
        require(last.project.id.equals(id) && CHAT_KINDS.contains(last.kind));
        var matches = db.createQuery("""
                select r from ProjectRead r where r.projectId = :project and r.readerId = :id
                """, ProjectRead.class).setParameter("project", id).setParameter("id", me).getResultList();
        ProjectRead receipt;
        if (matches.isEmpty()) {
            receipt = new ProjectRead();
            receipt.projectId = id;
            receipt.readerId = me;
            db.persist(receipt);
        } else {
            receipt = matches.get(0);
        }
        if (receipt.throughId < through) {
            receipt.throughId = through;
            memberIds(project).stream().filter(user -> !user.equals(me)).forEach(user -> signals.chatChanged(user, "project-" + id));
        }
    }

    private Project room(Long id, Long me, LockModeType lock) {
        Project project = found(db.find(Project.class, id, lock));
        require(!project.hidden && memberIds(project).contains(me));
        return project;
    }

    private Set<Long> memberIds(Project project) {
        Set<Long> ids = new HashSet<>(db.createQuery("""
                select a.applicant.id from ProjectApplication a where a.project.id = :id and a.status = :accepted
                """, Long.class).setParameter("id", project.id)
                .setParameter("accepted", ProjectApplication.Status.ACCEPTED).getResultList());
        ids.add(project.owner.getId());
        return ids;
    }
}
