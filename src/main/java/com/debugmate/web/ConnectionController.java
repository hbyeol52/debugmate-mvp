package com.debugmate.web;

import com.debugmate.connection.*;
import com.debugmate.community.CommunitySignals;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import static com.debugmate.community.CommunityAccess.*;
import com.debugmate.user.*;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/connections")
public class ConnectionController {
    private final ConnectionRequestRepository requests;
    private final UserAccountRepository users;
    private final CommunitySignals signals;
    @PersistenceContext private EntityManager db;
    public ConnectionController(ConnectionRequestRepository requests, UserAccountRepository users, CommunitySignals signals) {
        this.requests = requests; this.users = users; this.signals = signals;
    }

    @PostMapping("/request") @Transactional
    String request(@RequestParam Long recipientId, @RequestParam ConnectionType type,
                   @RequestParam(required=false) String message, Principal principal, RedirectAttributes redirect) {
        UserAccount me = currentUser(principal);
        UserAccount recipient = users.findById(recipientId).orElseThrow();
        require(me.getRole() != UserRole.ADMIN && me.getApprovalStatus() == ApprovalStatus.APPROVED);
        db.find(UserAccount.class, me.getId(), LockModeType.PESSIMISTIC_WRITE);
        if (me.getId().equals(recipientId) || !recipient.isDirectoryVisible() || !recipient.isAvailableForRequests()) {
            redirect.addFlashAttribute("message", "현재 요청을 보낼 수 없는 사용자입니다.");
            return "redirect:/developers/" + recipientId;
        }
        var latest = requests.findFirstByRequesterIdAndRecipientIdAndTypeOrderByCreatedAtDesc(me.getId(), recipientId, type);
        if (latest.isPresent() && latest.get().getStatus() == ConnectionStatus.PENDING) {
            redirect.addFlashAttribute("message", "이미 처리 대기 중인 요청이 있습니다.");
            return "redirect:/developers/" + recipientId;
        }
        ConnectionRequest request = new ConnectionRequest();
        request.setRequester(me); request.setRecipient(recipient); request.setType(type);
        request.setMessage(message == null || message.isBlank() ? type.getLabel() + "을 요청합니다." : input(message, 500));
        requests.save(request);
        signals.notify(recipientId, type.getLabel() + " 요청이 도착했습니다.", "/profile");
        redirect.addFlashAttribute("message", type.getLabel() + " 요청을 보냈습니다.");
        return "redirect:/developers/" + recipientId;
    }

    @PostMapping("/{id}/respond") @Transactional
    String respond(@PathVariable Long id, @RequestParam ConnectionStatus status, Principal principal, RedirectAttributes redirect) {
        ConnectionRequest request = found(db.find(ConnectionRequest.class, id, LockModeType.PESSIMISTIC_WRITE));
        require(request.getRecipient().getEmail().equalsIgnoreCase(principal.getName()));
        valid(request.getStatus() == ConnectionStatus.PENDING
                && (status == ConnectionStatus.ACCEPTED || status == ConnectionStatus.REJECTED), "대기 중인 요청만 처리할 수 있습니다.");
        request.setStatus(status);
        signals.notify(request.getRequester().getId(), request.getType().getLabel() + " 요청이 " + status.getLabel() + " 처리되었습니다.",
                status == ConnectionStatus.ACCEPTED ? "/connections/" + id + "/session" : "/profile");
        redirect.addFlashAttribute("message", "요청을 " + status.getLabel() + " 처리했습니다.");
        if (status == ConnectionStatus.ACCEPTED) {
            signals.chatChanged(request.getRequester().getId(), id.toString());
            return "redirect:/profile?chatRoom=" + id;
        }
        return "redirect:/profile";
    }

    private UserAccount currentUser(Principal principal) { return users.findByEmailIgnoreCase(principal.getName()).orElseThrow(); }
}
