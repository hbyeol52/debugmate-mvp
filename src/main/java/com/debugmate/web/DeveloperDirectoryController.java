package com.debugmate.web;

import com.debugmate.connection.*;
import com.debugmate.community.CommunitySignals;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.debugmate.user.*;
import java.security.Principal;
import java.util.*;
import java.util.stream.Stream;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/developers")
public class DeveloperDirectoryController {
    private final UserAccountRepository users;
    private final ConnectionRequestRepository connections;
    private final CommunitySignals signals;
    @PersistenceContext private EntityManager db;
    public DeveloperDirectoryController(UserAccountRepository users, ConnectionRequestRepository connections, CommunitySignals signals) {
        this.users = users; this.connections = connections; this.signals = signals;
    }

    @GetMapping
    String directory(@RequestParam(required=false) String keyword,
                     @RequestParam(required=false) UserRole role,
                     @RequestParam(required=false) String tech,
                     @RequestParam(required=false) String interest,
                     @RequestParam(required=false) String purpose,
                     @RequestParam(required=false) String careerLevel,
                     @RequestParam(required=false, defaultValue="false") boolean availableOnly,
                     Principal principal, Model model) {
        UserAccount me = currentUser(principal);
        Stream<UserAccount> stream = users.findAll().stream()
                .filter(u -> !u.getId().equals(me.getId()))
                .filter(UserAccount::isDirectoryVisible);
        if (role != null && role != UserRole.ADMIN) stream = stream.filter(u -> u.getRole() == role);
        if (has(keyword)) stream = stream.filter(u -> contains(u.getDisplayName(), keyword) || contains(u.getCareerSummary(), keyword) || contains(u.getTechStack(), keyword));
        if (has(tech)) stream = stream.filter(u -> contains(u.getTechStack(), tech));
        if (has(interest)) stream = stream.filter(u -> contains(u.getInterests(), interest));
        if (has(purpose)) stream = stream.filter(u -> contains(u.getActivityPurposes(), purpose));
        if (has(careerLevel)) stream = stream.filter(u -> careerLevel.equals(u.getCareerLevel()));
        if (availableOnly) stream = stream.filter(UserAccount::isAvailableForRequests);
        model.addAttribute("developers", stream.sorted(Comparator.comparing(UserAccount::getCreatedAt).reversed()).toList());
        model.addAttribute("keyword", keyword); model.addAttribute("role", role); model.addAttribute("tech", tech);
        model.addAttribute("interest", interest); model.addAttribute("purpose", purpose);
        model.addAttribute("careerLevel", careerLevel); model.addAttribute("availableOnly", availableOnly);
        return "developers/list";
    }

    @GetMapping("/{id}")
    String detail(@PathVariable Long id, Principal principal, Model model) {
        UserAccount me = principal == null ? null : currentUser(principal);
        if (me != null && id.equals(me.getId()) && me.getRole() != UserRole.ADMIN) return "redirect:/profile";
        UserAccount developer = users.findById(id).filter(UserAccount::isProfileCompleted)
                .filter(u -> u.getRole() != UserRole.ADMIN && u.getApprovalStatus() == ApprovalStatus.APPROVED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        boolean allowed = switch (developer.getProfileVisibility()) {
            case PUBLIC -> true;
            case MEMBERS -> me != null;
            case PRIVATE -> me != null && me.getRole() == UserRole.ADMIN;
        };
        if (!allowed) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        Map<ConnectionType, ConnectionRequest> requestMap = new EnumMap<>(ConnectionType.class);
        boolean canInteract = me != null && me.getRole() != UserRole.ADMIN && me.getApprovalStatus() == ApprovalStatus.APPROVED;
        if (canInteract) {
            for (ConnectionType type : ConnectionType.values())
                connections.findFirstByRequesterIdAndRecipientIdAndTypeOrderByCreatedAtDesc(me.getId(), id, type).ifPresent(r -> requestMap.put(type, r));
        }
        model.addAttribute("developer", developer);
        model.addAttribute("requestMap", requestMap);
        model.addAttribute("canInteract", canInteract);
        model.addAttribute("following", canInteract && signals.followsDeveloper(me.getId(), id));
        model.addAttribute("hearted", canInteract && signals.hearted(me.getId(), id));
        model.addAttribute("hearts", signals.hearts(id));
        model.addAttribute("reviews", db.createQuery("""
                select f from ConnectionFeedback f where f.subject.id = :id and f.evaluation = false and f.publicReview = true and f.hidden = false order by f.id desc
                """, ConnectionFeedback.class).setParameter("id", id).setMaxResults(50).getResultList());
        return "developers/detail";
    }

    private UserAccount currentUser(Principal principal) { return users.findByEmailIgnoreCase(principal.getName()).orElseThrow(); }
    private boolean has(String value) { return value != null && !value.isBlank(); }
    private boolean contains(String source, String query) { return source != null && source.toLowerCase(Locale.ROOT).contains(query.trim().toLowerCase(Locale.ROOT)); }
}
