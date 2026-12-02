package com.debugmate.web;

import com.debugmate.user.UserAccount;
import com.debugmate.user.UserAccountRepository;
import com.debugmate.user.UserRole;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.transaction.annotation.Transactional;

@ControllerAdvice
public class ProfileSetupAdvice {
    private final UserAccountRepository repository;
    public ProfileSetupAdvice(UserAccountRepository repository) { this.repository = repository; }

    @ModelAttribute("profileSetupRequired")
    @Transactional
    boolean profileSetupRequired(Principal principal, HttpServletRequest request) {
        if (principal == null || request.getRequestURI().startsWith("/profile")) return false;
        UserAccount user = repository.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null || user.getRole() == UserRole.ADMIN || user.isProfileCompleted() || user.isProfilePromptShown()) return false;
        user.setProfilePromptShown(true);
        repository.save(user);
        return true;
    }
}
