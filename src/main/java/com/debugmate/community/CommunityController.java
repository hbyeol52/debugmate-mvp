package com.debugmate.community;

import static com.debugmate.community.CommunityAccess.*;

import com.debugmate.connection.ConnectionFeedback;
import com.debugmate.user.*;
import jakarta.persistence.*;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@Transactional
public class CommunityController {
    @PersistenceContext private EntityManager db;
    private final CommunityAccess access;
    private final CommunitySignals signals;

    public CommunityController(CommunityAccess access, CommunitySignals signals) {
        this.access = access;
        this.signals = signals;
    }

    @PostMapping("/community/follow/developer/{id}")
    String followDeveloper(@PathVariable Long id, @RequestParam boolean following, Principal principal) {
        UserAccount me = access.member(principal);
        UserAccount developer = found(db.find(UserAccount.class, id));
        require(!me.getId().equals(id) && developer.isDirectoryVisible());
        signals.follow(me.getId(), Follow.Target.DEVELOPER, id, following);
        return "redirect:/developers/" + id;
    }

    @PostMapping("/community/heart/{id}")
    String heart(@PathVariable Long id, @RequestParam boolean hearted, Principal principal) {
        UserAccount me = access.member(principal);
        UserAccount developer = found(db.find(UserAccount.class, id));
        require(!me.getId().equals(id) && developer.isDirectoryVisible());
        signals.follow(me.getId(), Follow.Target.HEART, id, hearted);
        return "redirect:/developers/" + id;
    }

    @PostMapping("/community/follow/project/{id}")
    String followProject(@PathVariable Long id, @RequestParam boolean following, Principal principal) {
        UserAccount me = access.member(principal);
        Project p = found(db.find(Project.class, id));
        require(!p.hidden && !p.owner.getId().equals(me.getId()));
        signals.follow(me.getId(), Follow.Target.PROJECT, id, following);
        ProjectApplication application = db.createQuery("""
                select a from ProjectApplication a where a.project.id = :project and a.applicant.id = :applicant
                """, ProjectApplication.class)
                .setParameter("project", id).setParameter("applicant", me.getId())
                .getResultStream().findFirst().orElse(null);
        if (following) {
            if (application == null) {
                application = new ProjectApplication();
                application.project = p;
                application.applicant = me;
                application.introduction = "프로젝트 팔로우를 통해 참여를 요청했습니다.";
                application.motivation = "프로젝트 활동과 대화에 참여하고 싶습니다.";
                application.skills = me.getTechStack() == null ? "" : me.getTechStack();
                db.persist(application);
            } else if (application.status == ProjectApplication.Status.REJECTED
                    || application.status == ProjectApplication.Status.REMOVED) {
                application.status = ProjectApplication.Status.PENDING;
            }
        } else if (application != null && application.status == ProjectApplication.Status.PENDING) {
            db.remove(application);
        }
        return "redirect:/projects/" + id;
    }

    @GetMapping("/community/notices")
    String notices(Principal principal, Model model) {
        Long id = access.member(principal).getId();
        model.addAttribute("notices", db.createQuery("select n from Notice n where n.recipientId = :id order by n.id desc", Notice.class)
                .setParameter("id", id).setMaxResults(100).getResultList());
        return "community/notices";
    }

    @GetMapping("/community/notices/unread")
    @ResponseBody
    long unread(Principal principal) {
        return db.createQuery("select count(n) from Notice n where n.recipientId = :id and n.seen = false", Long.class)
                .setParameter("id", access.member(principal).getId()).getSingleResult();
    }

    @GetMapping("/community/notices/recent")
    @ResponseBody
    List<Map<String, Object>> recentNotices(Principal principal) {
        Long id = access.member(principal).getId();
        return db.createQuery("select n from Notice n where n.recipientId = :id order by n.id desc", Notice.class)
                .setParameter("id", id).setMaxResults(8).getResultList().stream()
                .map(n -> {
                    Map<String, Object> item = new HashMap<>();
                    item.put("id", n.id);
                    item.put("message", n.message);
                    item.put("path", n.path);
                    item.put("seen", n.seen);
                    item.put("createdAt", n.createdAt.toString());
                    return item;
                })
                .toList();
    }

    @GetMapping(value = "/community/notices/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter events(Principal principal) {
        return signals.subscribe(access.member(principal).getId());
    }

    @PostMapping("/community/notices/{id}/open")
    String open(@PathVariable Long id, Principal principal) {
        Notice notice = found(db.find(Notice.class, id));
        require(notice.recipientId.equals(access.member(principal).getId()));
        notice.seen = true;
        return "redirect:" + notice.path;
    }

    @PostMapping("/community/notices/read-all")
    String readAll(Principal principal) {
        db.createQuery("update Notice n set n.seen = true where n.recipientId = :id and n.seen = false")
                .setParameter("id", access.member(principal).getId()).executeUpdate();
        return "redirect:/community/notices";
    }

    @PostMapping("/community/report/{target}/{id}")
    String report(@PathVariable String target, @PathVariable Long id, @RequestParam String reason,
                  Principal principal, RedirectAttributes redirect) {
        UserAccount reporter = access.member(principal);
        db.find(UserAccount.class, reporter.getId(), LockModeType.PESSIMISTIC_WRITE);
        CommunityReport r = new CommunityReport();
        r.reporter = reporter;
        r.targetId = id;
        r.reason = required(reason, 1000);
        r.targetType = switch (target) {
            case "project" -> CommunityReport.Target.PROJECT;
            case "post" -> CommunityReport.Target.POST;
            case "comment" -> CommunityReport.Target.COMMENT;
            case "project-review" -> CommunityReport.Target.PROJECT_REVIEW;
            case "connection-review" -> CommunityReport.Target.CONNECTION_REVIEW;
            default -> found(null);
        };
        switch (r.targetType) {
            case PROJECT -> {
                Project p = found(db.find(Project.class, id));
                require(!p.hidden && !p.owner.getId().equals(reporter.getId()));
                r.targetTitle = p.title;
                r.targetPath = "/projects/" + id;
            }
            case POST -> {
                BoardPost p = found(db.find(BoardPost.class, id));
                require(!p.hidden && !p.author.getId().equals(reporter.getId()));
                r.targetTitle = p.title;
                r.targetPath = "/board/" + id;
            }
            case COMMENT -> {
                BoardComment c = found(db.find(BoardComment.class, id));
                require(!c.hidden && !c.post.hidden && !c.author.getId().equals(reporter.getId()));
                r.targetTitle = c.post.title + "의 댓글";
                r.targetPath = "/board/" + c.post.id + "#comment-" + c.id;
            }
            case PROJECT_REVIEW -> {
                ProjectEntry e = found(db.find(ProjectEntry.class, id));
                require(e.kind == ProjectEntry.Kind.REVIEW && !e.hidden && !e.project.hidden
                        && (e.publicReview || e.author.getId().equals(reporter.getId())));
                r.targetTitle = e.project.title + "의 후기";
                r.targetPath = "/projects/" + e.project.id + "#project-review-" + e.id;
            }
            case CONNECTION_REVIEW -> {
                ConnectionFeedback f = found(db.find(ConnectionFeedback.class, id));
                require(!f.evaluation && !f.hidden
                        && (f.publicReview || f.author.getId().equals(reporter.getId()) || f.subject.getId().equals(reporter.getId())));
                r.targetTitle = f.room.getType().getLabel() + " 후기";
                boolean participant = f.author.getId().equals(reporter.getId()) || f.subject.getId().equals(reporter.getId());
                require(participant || f.subject.isDirectoryVisible());
                r.targetPath = participant ? "/connections/" + f.room.getId() + "/session"
                        : "/developers/" + f.subject.getId() + "#connection-review-" + f.id;
            }
        }
        boolean exists = db.createQuery("""
                select count(r) from CommunityReport r where r.reporter.id = :who and r.targetType = :type and r.targetId = :id
                """, Long.class).setParameter("who", reporter.getId()).setParameter("type", r.targetType)
                .setParameter("id", id).getSingleResult() > 0;
        if (!exists) db.persist(r);
        redirect.addFlashAttribute("communityMessage", exists ? "이미 신고한 항목입니다." : "신고가 접수되었습니다.");
        return "redirect:" + r.targetPath;
    }

    @GetMapping("/admin/community")
    String moderation(Model model) {
        model.addAttribute("reports", db.createQuery("select r from CommunityReport r order by r.id desc", CommunityReport.class)
                .setMaxResults(200).getResultList());
        LocalDateTime deadline = LocalDateTime.now().minusDays(7);
        model.addAttribute("projectEvaluations", db.createQuery("""
                select e from ProjectEntry e where e.kind = :kind and
                (e.project.completedAt <= :deadline or exists (select other.id from ProjectEntry other
                    where other.project = e.project and other.kind = :kind and other.author = e.subject and other.subject = e.author))
                order by e.id desc
                """, ProjectEntry.class).setParameter("kind", ProjectEntry.Kind.EVALUATION)
                .setParameter("deadline", deadline).setMaxResults(200).getResultList());
        model.addAttribute("connectionEvaluations", db.createQuery("""
                select f from ConnectionFeedback f where f.evaluation = true and
                (f.room.completedAt <= :deadline or exists (select other.id from ConnectionFeedback other
                    where other.room = f.room and other.evaluation = true and other.author = f.subject))
                order by f.id desc
                """, ConnectionFeedback.class).setParameter("deadline", deadline).setMaxResults(200).getResultList());
        return "community/moderation";
    }

    @PostMapping("/admin/community/suggestions/{id}")
    String answer(@PathVariable Long id, @RequestParam BoardPost.SuggestionStatus status, @RequestParam String reply) {
        BoardPost post = found(db.find(BoardPost.class, id, LockModeType.PESSIMISTIC_WRITE));
        valid(!post.hidden && post.category == BoardPost.Category.SUGGESTION, "건의 게시글에서만 답변할 수 있습니다.");
        post.suggestionStatus = status;
        post.adminReply = required(reply, 2000);
        signals.notify(post.author.getId(), "건의에 관리자 답변이 등록되었습니다.", "/board/" + id);
        return "redirect:/board/" + id;
    }

    @PostMapping("/admin/community/{id}")
    String moderate(@PathVariable Long id, @RequestParam CommunityReport.Resolution resolution) {
        CommunityReport r = found(db.find(CommunityReport.class, id, LockModeType.PESSIMISTIC_WRITE));
        valid(r.resolution == CommunityReport.Resolution.OPEN && resolution != CommunityReport.Resolution.OPEN, "처리 가능한 신고가 아닙니다.");
        valid(resolution != CommunityReport.Resolution.STOPPED || r.targetType == CommunityReport.Target.PROJECT, "프로젝트만 종료할 수 있습니다.");
        if (resolution == CommunityReport.Resolution.HIDDEN || resolution == CommunityReport.Resolution.STOPPED) {
            switch (r.targetType) {
                case PROJECT -> {
                    Project p = found(db.find(Project.class, r.targetId, LockModeType.PESSIMISTIC_WRITE));
                    if (resolution == CommunityReport.Resolution.HIDDEN) p.hidden = true;
                    else p.state = Project.State.STOPPED;
                    signals.projectActivity(p, p.title + "에 대한 관리자 조치가 적용되었습니다.");
                }
                case POST -> found(db.find(BoardPost.class, r.targetId, LockModeType.PESSIMISTIC_WRITE)).hidden = true;
                case COMMENT -> found(db.find(BoardComment.class, r.targetId, LockModeType.PESSIMISTIC_WRITE)).hidden = true;
                case PROJECT_REVIEW -> found(db.find(ProjectEntry.class, r.targetId, LockModeType.PESSIMISTIC_WRITE)).hidden = true;
                case CONNECTION_REVIEW -> found(db.find(ConnectionFeedback.class, r.targetId, LockModeType.PESSIMISTIC_WRITE)).hidden = true;
            }
        }
        r.resolution = resolution;
        return "redirect:/admin/community";
    }
}
