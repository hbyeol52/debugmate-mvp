package com.debugmate.admin;

import com.debugmate.user.*;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller @RequestMapping("/admin")
public class AdminController {
    private final UserAccountRepository repository;
    private final ProfileSubmissionRepository submissions;
    public AdminController(UserAccountRepository repository, ProfileSubmissionRepository submissions) {
        this.repository = repository; this.submissions = submissions;
    }
    @GetMapping("/seniors") String seniors(Model model) {
        model.addAttribute("applicants", repository.findByRoleAndApprovalStatusOrderByCreatedAtAsc(UserRole.SENIOR, ApprovalStatus.PENDING));
        return "admin/seniors";
    }
    @PostMapping("/seniors/{id}/approve") @Transactional
    String approve(@PathVariable Long id, RedirectAttributes redirect) {
        UserAccount user = repository.findById(id).orElseThrow();
        if (user.getRole() == UserRole.SENIOR) user.setApprovalStatus(ApprovalStatus.APPROVED);
        redirect.addFlashAttribute("message", "시니어 가입을 승인했습니다. 승인된 사용자는 이제 로그인할 수 있습니다.");
        return "redirect:/";
    }
    @PostMapping("/seniors/{id}/reject") @Transactional
    String reject(@PathVariable Long id, RedirectAttributes redirect) {
        UserAccount user = repository.findById(id).orElseThrow();
        if (user.getRole() == UserRole.SENIOR) user.setApprovalStatus(ApprovalStatus.REJECTED);
        redirect.addFlashAttribute("message", "시니어 가입을 반려했습니다."); return "redirect:/admin/seniors";
    }

    @GetMapping("/profiles")
    String profiles(Model model) {
        model.addAttribute("submissions", submissions.findByStatusOrderBySubmittedAtAsc(ProfileReviewStatus.PENDING));
        return "admin/profiles";
    }

    @PostMapping("/profiles/{id}/approve") @Transactional
    String approveProfile(@PathVariable Long id, RedirectAttributes redirect) {
        ProfileSubmission s = submissions.findById(id).orElseThrow();
        if (s.getStatus() != ProfileReviewStatus.PENDING) return "redirect:/admin/profiles";
        UserAccount user = s.getUser();
        user.setDisplayName(s.getDisplayName()); user.setCareerSummary(s.getCareerSummary());
        user.setTechStack(s.getTechStack()); user.setInterests(s.getInterests());
        user.setActivityPurposes(s.getActivityPurposes()); user.setCareerLevel(s.getCareerLevel());
        user.setAvailableForRequests(s.isAvailableForRequests()); user.setPortfolioUrl(s.getPortfolioUrl());
        user.setCustomCss(s.getCustomCss()); user.setProfileCompleted(true);
        s.setStatus(ProfileReviewStatus.APPROVED); s.setReviewedAt(java.time.LocalDateTime.now());
        redirect.addFlashAttribute("message", user.getDisplayName() + "님의 프로필을 승인했습니다.");
        return "redirect:/admin/profiles";
    }

    @PostMapping("/profiles/{id}/reject") @Transactional
    String rejectProfile(@PathVariable Long id, RedirectAttributes redirect) {
        ProfileSubmission s = submissions.findById(id).orElseThrow();
        s.setStatus(ProfileReviewStatus.REJECTED); s.setReviewedAt(java.time.LocalDateTime.now());
        redirect.addFlashAttribute("message", s.getUser().getDisplayName() + "님의 프로필 신청을 반려했습니다.");
        return "redirect:/admin/profiles";
    }
}
