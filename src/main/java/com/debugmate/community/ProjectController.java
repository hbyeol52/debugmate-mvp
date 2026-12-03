package com.debugmate.community;

import static com.debugmate.community.CommunityAccess.*;
import static com.debugmate.community.ProjectApplication.Status.*;

import com.debugmate.user.*;
import jakarta.persistence.*;
import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/projects")
@Transactional
public class ProjectController {
    @PersistenceContext private EntityManager db;
    private final CommunityAccess access;
    private final CommunitySignals signals;

    public ProjectController(CommunityAccess access, CommunitySignals signals) {
        this.access = access;
        this.signals = signals;
    }

    @GetMapping
    String list(@RequestParam(defaultValue = "") String q, @RequestParam(required = false) Project.Kind kind,
                @RequestParam(required = false) Project.Mode mode, @RequestParam(required = false) Project.State state,
                @RequestParam(required = false) UserRole role, Model model) {
        String keyword = "%" + input(q, 100).toLowerCase(Locale.ROOT) + "%";
        model.addAttribute("projects", db.createQuery("""
                select p from Project p where p.hidden = false
                and (:kind is null or p.kind = :kind) and (:mode is null or p.mode = :mode)
                and (:state is null or p.state = :state) and (:role is null or p.owner.role = :role)
                and (lower(p.title) like :q or lower(p.stack) like :q or lower(p.field) like :q)
                order by p.id desc
                """, Project.class).setParameter("kind", kind).setParameter("mode", mode).setParameter("state", state)
                .setParameter("role", role).setParameter("q", keyword).getResultList());
        model.addAttribute("q", q);
        model.addAttribute("kind", kind);
        model.addAttribute("mode", mode);
        model.addAttribute("state", state);
        model.addAttribute("role", role);
        return "community/projects";
    }

    @GetMapping("/new")
    String createForm(Principal principal, Model model) {
        access.member(principal);
        model.addAttribute("project", new Project());
        return "community/project-form";
    }

    @GetMapping("/{id}/edit")
    String editForm(@PathVariable Long id, Principal principal, Model model) {
        Project project = visible(id);
        require(project.owner.getId().equals(access.member(principal).getId()));
        model.addAttribute("project", project);
        return "community/project-form";
    }

    @PostMapping("/save")
    String save(@RequestParam(required = false) Long id, @RequestParam String title, @RequestParam String summary,
                @RequestParam Project.Kind kind, @RequestParam Project.Mode mode, @RequestParam String field,
                @RequestParam String stack, @RequestParam String purpose, @RequestParam String outcome,
                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate recruitFrom,
                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate recruitUntil,
                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate activityFrom,
                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate activityUntil,
                @RequestParam int capacity, Principal principal) {
        Project p = id == null ? new Project() : locked(id);
        UserAccount user = access.member(principal);
        require(kind != Project.Kind.MENTORING_CLUB || user.getRole() == UserRole.SENIOR);
        require(id == null || p.owner.getId().equals(user.getId()));
        valid(id == null || p.state == Project.State.RECRUITING || p.state == Project.State.CLOSED, "모집 단계에서만 수정할 수 있습니다.");
        valid(!recruitUntil.isBefore(recruitFrom) && !activityUntil.isBefore(activityFrom), "기간의 시작일과 종료일을 확인해 주세요.");
        valid(capacity >= 2 && capacity <= 100 && (id == null || capacity >= memberCount(id)), "정원은 현재 참여 인원 이상인 2~100명이어야 합니다.");
        p.owner = user;
        p.kind = kind;
        p.mode = mode;
        p.title = required(title, 100);
        p.summary = required(summary, 200);
        p.field = required(field, 100);
        p.stack = required(stack, 300);
        p.purpose = required(purpose, 2000);
        p.outcome = required(outcome, 1000);
        p.recruitFrom = recruitFrom;
        p.recruitUntil = recruitUntil;
        p.activityFrom = activityFrom;
        p.activityUntil = activityUntil;
        p.capacity = capacity;
        if (id == null) {
            db.persist(p);
            signals.developerActivity(user.getId(), user.getDisplayName() + " 님이 모집글을 작성했습니다.", "/projects/" + p.id);
        }
        return "redirect:/projects/" + p.id;
    }

    @GetMapping("/{id}")
    String detail(@PathVariable Long id, Principal principal, Model model) {
        Project p = visible(id);
        UserAccount me = access.user(principal);
        boolean owner = p.owner.getId().equals(me.getId());
        List<ProjectApplication> applications = applications(id);
        var members = applications.stream().filter(a -> a.status == ACCEPTED).toList();
        var mine = applications.stream().filter(a -> a.applicant.getId().equals(me.getId())).findFirst().orElse(null);
        boolean member = owner || mine != null && mine.status == ACCEPTED;
        boolean following = signals.followsProject(me.getId(), id);
        model.addAttribute("project", p);
        model.addAttribute("owner", owner);
        model.addAttribute("member", member);
        model.addAttribute("members", members);
        model.addAttribute("memberCount", members.size() + 1);
        model.addAttribute("applications", owner ? applications : List.of());
        model.addAttribute("mine", mine);
        model.addAttribute("canApply", !owner && mine == null && isOpen(p) && me.getRole() != UserRole.ADMIN
                && me.getApprovalStatus() == ApprovalStatus.APPROVED && members.size() + 1 < p.capacity);
        model.addAttribute("following", following);
        model.addAttribute("entries", db.createQuery("""
                select e from ProjectEntry e where e.project.id = :id and e.hidden = false and
                ((e.kind = :review and (e.publicReview = true or e.author.id = :viewer or :admin = true))
                    or (:member = true and e.kind in :shared)) order by e.id desc
                """, ProjectEntry.class).setParameter("id", id).setParameter("member", member)
                .setParameter("viewer", me.getId()).setParameter("admin", me.getRole() == UserRole.ADMIN)
                .setParameter("review", ProjectEntry.Kind.REVIEW)
                .setParameter("shared", List.of(ProjectEntry.Kind.ACTIVITY, ProjectEntry.Kind.ANNOUNCEMENT)).getResultList());
        model.addAttribute("viewerId", me.getId());
        model.addAttribute("evaluationOpen", p.completedAt != null && p.completedAt.plusDays(7).isAfter(LocalDateTime.now()));
        return "community/project";
    }

    @PostMapping("/{id}/apply")
    String apply(@PathVariable Long id, @RequestParam String introduction, @RequestParam String motivation,
                 @RequestParam String skills, @RequestParam(defaultValue = "") String portfolio, Principal principal) {
        Project p = locked(id);
        UserAccount me = access.member(principal);
        require(!p.owner.getId().equals(me.getId()));
        valid(isOpen(p) && memberCount(id) < p.capacity, "모집 기간이 아니거나 정원이 찼습니다.");
        valid(applications(id).stream().noneMatch(a -> a.applicant.getId().equals(me.getId())), "이미 지원했습니다.");
        ProjectApplication application = new ProjectApplication();
        application.project = p;
        application.applicant = me;
        application.introduction = required(introduction, 1000);
        application.motivation = required(motivation, 1000);
        application.skills = required(skills, 300);
        application.portfolio = input(portfolio, 500);
        db.persist(application);
        signals.notify(p.owner.getId(), p.title + "에 새 지원이 도착했습니다.", "/projects/" + id);
        return "redirect:/projects/" + id;
    }

    @PostMapping("/{id}/applications/{applicationId}")
    String decide(@PathVariable Long id, @PathVariable Long applicationId,
                  @RequestParam ProjectApplication.Status status, @RequestParam(defaultValue = "") String role,
                  Principal principal) {
        Project p = owned(id, principal);
        ProjectApplication a = found(db.find(ProjectApplication.class, applicationId));
        require(a.project.id.equals(id));
        valid(p.state != Project.State.COMPLETED && p.state != Project.State.STOPPED, "종료된 모집입니다.");
        switch (status) {
            case ACCEPTED -> {
                valid(a.status == ACCEPTED || a.status == PENDING && memberCount(id) < p.capacity, "승인할 수 없거나 정원이 찼습니다.");
                a.memberRole = role.isBlank() ? "멤버" : required(role, 60);
            }
            case REJECTED -> valid(a.status == PENDING, "대기 중인 지원만 거절할 수 있습니다.");
            case REMOVED -> valid(a.status == ACCEPTED, "승인된 멤버만 내보낼 수 있습니다.");
            default -> valid(false, "처리할 수 없는 상태입니다.");
        }
        boolean wasAccepted = a.status == ProjectApplication.Status.ACCEPTED;
        if (a.status != status) signals.notify(a.applicant.getId(), p.title + " 지원 상태가 변경되었습니다.", "/projects/" + id);
        a.status = status;
        if (status == ProjectApplication.Status.ACCEPTED && !wasAccepted) {
            signals.chatChanged(a.applicant.getId(), "project-" + id);
        }
        if (p.state == Project.State.RECRUITING && memberCount(id) >= p.capacity) p.state = Project.State.CLOSED;
        return "redirect:/projects/" + id;
    }

    @PostMapping("/{id}/state")
    String state(@PathVariable Long id, @RequestParam Project.State state, Principal principal) {
        Project p = owned(id, principal);
        boolean allowed = switch (p.state) {
            case RECRUITING -> state == Project.State.CLOSED || state == Project.State.STOPPED;
            case CLOSED -> state == Project.State.ACTIVE || state == Project.State.STOPPED
                    || state == Project.State.RECRUITING && memberCount(id) < p.capacity && !LocalDate.now().isAfter(p.recruitUntil);
            case ACTIVE -> state == Project.State.COMPLETED || state == Project.State.STOPPED;
            case COMPLETED, STOPPED -> false;
        };
        valid(allowed, "이 상태로 변경할 수 없습니다.");
        p.state = state;
        if (state == Project.State.COMPLETED) p.completedAt = LocalDateTime.now();
        signals.projectActivity(p, p.title + " 진행 상태가 변경되었습니다.");
        return "redirect:/projects/" + id;
    }

    @PostMapping("/{id}/entries")
    String entry(@PathVariable Long id, @RequestParam ProjectEntry.Kind kind, @RequestParam String content,
                 @RequestParam(required = false) Long subjectId, @RequestParam(required = false) Integer rating,
                 @RequestParam(defaultValue = "true") boolean publicReview, Principal principal) {
        Project p = locked(id);
        UserAccount me = access.member(principal);
        require(isMember(p, me.getId()));
        ProjectEntry e = new ProjectEntry();
        e.project = p;
        e.author = me;
        e.kind = kind;
        e.content = required(content, kind == ProjectEntry.Kind.MESSAGE ? 1000 : 2000);
        switch (kind) {
            case ANNOUNCEMENT -> require(p.owner.getId().equals(me.getId()));
            case REVIEW, EVALUATION -> {
                valid(p.state == Project.State.COMPLETED, "완료된 프로젝트에서 작성할 수 있습니다.");
                if (kind == ProjectEntry.Kind.EVALUATION) {
                    valid(subjectId != null && !me.getId().equals(subjectId) && isMember(p, subjectId), "평가할 멤버를 선택해 주세요.");
                    valid(p.completedAt != null && p.completedAt.plusDays(7).isAfter(LocalDateTime.now()), "평가 기간이 종료되었습니다.");
                    valid(rating != null && rating >= 1 && rating <= 5, "평점을 1~5점으로 입력해 주세요.");
                    e.subject = db.getReference(UserAccount.class, subjectId);
                    e.rating = rating;
                    valid(db.createQuery("""
                            select count(e) from ProjectEntry e where e.project.id = :id and e.author.id = :author
                            and e.subject.id = :subject and e.kind = :kind
                            """, Long.class).setParameter("id", id).setParameter("author", me.getId())
                            .setParameter("subject", subjectId).setParameter("kind", kind).getSingleResult() == 0, "이미 평가한 멤버입니다.");
                } else {
                    e.publicReview = publicReview;
                }
            }
            case ACTIVITY -> valid(p.state == Project.State.ACTIVE, "진행 중인 프로젝트에서 활동을 기록할 수 있습니다.");
            default -> { }
        }
        db.persist(e);
        if (kind == ProjectEntry.Kind.MESSAGE || kind == ProjectEntry.Kind.ANNOUNCEMENT) {
            signals.projectMessage(p, me.getId(), applications(id));
            return "redirect:/projects/" + id + "?projectChat=" + id;
        }
        if (kind == ProjectEntry.Kind.ACTIVITY) signals.projectActivity(p, p.title + "에 새 활동이 등록되었습니다.");
        return "redirect:/projects/" + id;
    }

    private Project visible(Long id) {
        Project p = found(db.find(Project.class, id));
        if (p.hidden) return found(null);
        return p;
    }

    private Project locked(Long id) {
        Project p = found(db.find(Project.class, id, LockModeType.PESSIMISTIC_WRITE));
        if (p.hidden) return found(null);
        return p;
    }

    private Project owned(Long id, Principal principal) {
        Project p = locked(id);
        require(p.owner.getId().equals(access.member(principal).getId()));
        return p;
    }

    private boolean isOpen(Project p) {
        LocalDate today = LocalDate.now();
        return p.state == Project.State.RECRUITING && !today.isBefore(p.recruitFrom) && !today.isAfter(p.recruitUntil);
    }

    private List<ProjectApplication> applications(Long id) {
        return db.createQuery("select a from ProjectApplication a where a.project.id = :id order by a.id", ProjectApplication.class)
                .setParameter("id", id).getResultList();
    }

    private long memberCount(Long id) {
        return 1 + db.createQuery("select count(a) from ProjectApplication a where a.project.id = :id and a.status = :status", Long.class)
                .setParameter("id", id).setParameter("status", ACCEPTED).getSingleResult();
    }

    private boolean isMember(Project p, Long userId) {
        return p.owner.getId().equals(userId) || applications(p.id).stream()
                .anyMatch(a -> a.status == ACCEPTED && a.applicant.getId().equals(userId));
    }
}
