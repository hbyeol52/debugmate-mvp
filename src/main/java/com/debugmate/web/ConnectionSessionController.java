package com.debugmate.web;

import static com.debugmate.community.CommunityAccess.*;

import com.debugmate.community.CommunityAccess;
import com.debugmate.community.CommunitySignals;
import com.debugmate.connection.*;
import com.debugmate.user.UserAccount;
import jakarta.persistence.*;
import java.security.Principal;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/connections/{id}/session")
@Transactional
public class ConnectionSessionController {
    @PersistenceContext private EntityManager db;
    private final CommunityAccess access;
    private final CommunitySignals signals;

    public ConnectionSessionController(CommunityAccess access, CommunitySignals signals) {
        this.access = access;
        this.signals = signals;
    }

    @GetMapping
    String view(@PathVariable Long id, Principal principal, Model model) {
        UserAccount me = access.member(principal);
        ConnectionRequest room = active(id, me, LockModeType.NONE);
        Long other = partner(room, me.getId()).getId();
        model.addAttribute("room", room);
        model.addAttribute("evaluationOpen", room.getCompletedAt() != null && room.getCompletedAt().plusDays(7).isAfter(LocalDateTime.now()));
        model.addAttribute("sessionReviews", db.createQuery("""
                select f from ConnectionFeedback f where f.room.id = :id and f.evaluation = false and f.hidden = false order by f.id
                """, ConnectionFeedback.class).setParameter("id", id).getResultList());
        model.addAttribute("partner", partner(room, me.getId()));
        model.addAttribute("canConfirm", other.equals(room.getScheduleProposerId()) && !room.isScheduleConfirmed());
        model.addAttribute("ownFeedback", db.createQuery("""
                select f from ConnectionFeedback f where f.room.id = :id and f.author.id = :author
                """, ConnectionFeedback.class).setParameter("id", id).setParameter("author", me.getId())
                .getResultList().stream().map(f -> f.evaluation).toList());
        return "community/session";
    }

    @PostMapping("/propose")
    String propose(@PathVariable Long id, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime scheduledAt,
                   Principal principal) {
        UserAccount me = access.member(principal);
        ConnectionRequest room = active(id, me, LockModeType.PESSIMISTIC_WRITE);
        valid(room.getCompletedAt() == null && scheduledAt.isAfter(LocalDateTime.now()), "앞으로 진행할 시간을 입력해 주세요.");
        room.setScheduledAt(scheduledAt);
        room.setScheduleProposerId(me.getId());
        room.setScheduleConfirmed(false);
        notifyPartner(room, me, "새 일정이 제안되었습니다.");
        return path(id);
    }

    @PostMapping("/respond")
    String respond(@PathVariable Long id, @RequestParam boolean accept, Principal principal) {
        UserAccount me = access.member(principal);
        ConnectionRequest room = active(id, me, LockModeType.PESSIMISTIC_WRITE);
        require(partner(room, me.getId()).getId().equals(room.getScheduleProposerId()));
        valid(room.getCompletedAt() == null && !room.isScheduleConfirmed() && room.getScheduledAt() != null
                && (!accept || room.getScheduledAt().isAfter(LocalDateTime.now())), "응답할 수 있는 일정이 없습니다.");
        room.setScheduleConfirmed(accept);
        if (!accept) {
            room.setScheduledAt(null);
            room.setScheduleProposerId(null);
        }
        notifyPartner(room, me, accept ? "일정이 확정되었습니다." : "일정이 거절되었습니다.");
        return path(id);
    }

    @PostMapping("/complete")
    String complete(@PathVariable Long id, Principal principal) {
        UserAccount me = access.member(principal);
        ConnectionRequest room = active(id, me, LockModeType.PESSIMISTIC_WRITE);
        valid(room.getCompletedAt() == null && (!room.isScheduleConfirmed() || !room.getScheduledAt().isAfter(LocalDateTime.now())),
                "예정된 활동이 시작된 뒤 완료할 수 있습니다.");
        room.setCompletedAt(LocalDateTime.now());
        notifyPartner(room, me, room.getType().getLabel() + " 활동이 완료되었습니다.");
        return path(id);
    }

    @PostMapping("/feedback")
    String feedback(@PathVariable Long id, @RequestParam boolean evaluation, @RequestParam String content,
                    @RequestParam(required = false) Integer rating, @RequestParam(defaultValue = "true") boolean publicReview, Principal principal) {
        UserAccount me = access.member(principal);
        ConnectionRequest room = active(id, me, LockModeType.PESSIMISTIC_WRITE);
        valid(room.getCompletedAt() != null, "활동 완료 후 후기를 작성할 수 있습니다.");
        var existing = db.createQuery("""
                select f from ConnectionFeedback f where f.room.id = :id and f.author.id = :author and f.evaluation = :evaluation
                """, ConnectionFeedback.class).setParameter("id", id).setParameter("author", me.getId())
                .setParameter("evaluation", evaluation).getResultList();
        if (existing.isEmpty()) {
            ConnectionFeedback f = new ConnectionFeedback();
            f.room = room;
            f.author = me;
            f.subject = partner(room, me.getId());
            f.evaluation = evaluation;
            f.publicReview = !evaluation && publicReview;
            if (evaluation) {
                valid(room.getCompletedAt().plusDays(7).isAfter(LocalDateTime.now()), "평가 기간이 종료되었습니다.");
                valid(rating != null && rating >= 1 && rating <= 5, "평점을 1~5점으로 입력해 주세요.");
                f.rating = rating;
            }
            f.content = required(content, 2000);
            db.persist(f);
        }
        return path(id);
    }

    private ConnectionRequest active(Long id, UserAccount user, LockModeType lock) {
        ConnectionRequest room = found(db.find(ConnectionRequest.class, id, lock));
        require(room.getStatus() == ConnectionStatus.ACCEPTED
                && (room.getRequester().getId().equals(user.getId()) || room.getRecipient().getId().equals(user.getId())));
        return room;
    }

    private UserAccount partner(ConnectionRequest room, Long id) {
        return room.getRequester().getId().equals(id) ? room.getRecipient() : room.getRequester();
    }

    private void notifyPartner(ConnectionRequest room, UserAccount me, String message) {
        signals.notify(partner(room, me.getId()).getId(), message, "/connections/" + room.getId() + "/session");
    }

    private String path(Long id) {
        return "redirect:/connections/" + id + "/session";
    }
}
