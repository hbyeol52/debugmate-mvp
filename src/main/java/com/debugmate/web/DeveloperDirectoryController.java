package com.debugmate.web;

import com.debugmate.connection.*;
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
    public DeveloperDirectoryController(UserAccountRepository users, ConnectionRequestRepository connections) {
        this.users = users; this.connections = connections;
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
                .filter(UserAccount::isProfileCompleted)
                .filter(u -> u.getRole() != UserRole.ADMIN)
                .filter(u -> u.getApprovalStatus() == ApprovalStatus.APPROVED);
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
        UserAccount me = currentUser(principal);
        UserAccount developer = users.findById(id).filter(UserAccount::isProfileCompleted)
                .filter(u -> u.getRole() != UserRole.ADMIN && u.getApprovalStatus() == ApprovalStatus.APPROVED).orElseThrow();
        if (developer.getId().equals(me.getId())) return "redirect:/profile";
        Map<ConnectionType, ConnectionRequest> requestMap = new EnumMap<>(ConnectionType.class);
        for (ConnectionType type : ConnectionType.values())
            connections.findFirstByRequesterIdAndRecipientIdAndTypeOrderByCreatedAtDesc(me.getId(), id, type).ifPresent(r -> requestMap.put(type, r));
        model.addAttribute("developer", developer);
        model.addAttribute("requestMap", requestMap);
        return "developers/detail";
    }

    private UserAccount currentUser(Principal principal) { return users.findByEmailIgnoreCase(principal.getName()).orElseThrow(); }
    private boolean has(String value) { return value != null && !value.isBlank(); }
    private boolean contains(String source, String query) { return source != null && source.toLowerCase(Locale.ROOT).contains(query.trim().toLowerCase(Locale.ROOT)); }
}
