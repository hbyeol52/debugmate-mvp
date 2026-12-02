package com.debugmate.web;

import com.debugmate.connection.*;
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
    public ConnectionController(ConnectionRequestRepository requests, UserAccountRepository users) { this.requests = requests; this.users = users; }

    @PostMapping("/request")
    String request(@RequestParam Long recipientId, @RequestParam ConnectionType type,
                   @RequestParam(required=false) String message, Principal principal, RedirectAttributes redirect) {
        UserAccount me = currentUser(principal);
        UserAccount recipient = users.findById(recipientId).orElseThrow();
        if (me.getId().equals(recipientId) || !recipient.isProfileCompleted() || !recipient.isAvailableForRequests()) {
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
        request.setMessage(message == null || message.isBlank() ? type.getLabel() + "을 요청합니다." : message.trim());
        requests.save(request);
        redirect.addFlashAttribute("message", type.getLabel() + " 요청을 보냈습니다.");
        return "redirect:/developers/" + recipientId;
    }

    @PostMapping("/{id}/respond") @Transactional
    String respond(@PathVariable Long id, @RequestParam ConnectionStatus status, Principal principal, RedirectAttributes redirect) {
        ConnectionRequest request = requests.findById(id).orElseThrow();
        if (!request.getRecipient().getEmail().equalsIgnoreCase(principal.getName())) throw new IllegalArgumentException("요청 처리 권한이 없습니다.");
        if (status != ConnectionStatus.ACCEPTED && status != ConnectionStatus.REJECTED) throw new IllegalArgumentException("잘못된 상태입니다.");
        request.setStatus(status);
        redirect.addFlashAttribute("message", "요청을 " + status.getLabel() + " 처리했습니다.");
        return "redirect:/profile";
    }

    private UserAccount currentUser(Principal principal) { return users.findByEmailIgnoreCase(principal.getName()).orElseThrow(); }
}
