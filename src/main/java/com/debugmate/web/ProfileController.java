package com.debugmate.web;

import com.debugmate.connection.ConnectionRequestRepository;
import com.debugmate.user.*;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ProfileController {
    private static final Set<String> ALLOWED_CSS = Set.of("background-color", "color", "border-color", "border-radius", "font-family", "font-size", "line-height");
    private static final Pattern COLOR = Pattern.compile("(?i)(#[0-9a-f]{3,8}|[a-z]{3,20}|rgba?\\([0-9.,% ]+\\))");
    private static final Pattern SIZE = Pattern.compile("[0-9]{1,3}(px|rem|em|%)");
    private static final Pattern FAMILY = Pattern.compile("[a-zA-Z0-9 ,.'\\\"-]{1,120}");
    private final UserAccountRepository users;
    private final ProfileSubmissionRepository submissions;
    private final ConnectionRequestRepository connections;

    public ProfileController(UserAccountRepository users, ProfileSubmissionRepository submissions,
                             ConnectionRequestRepository connections) {
        this.users = users; this.submissions = submissions; this.connections = connections;
    }

    @GetMapping("/profile")
    String myProfile(Principal principal, Model model) {
        UserAccount user = currentUser(principal);
        model.addAttribute("user", user);
        model.addAttribute("submission", submissions.findFirstByUserIdOrderBySubmittedAtDesc(user.getId()).orElse(null));
        model.addAttribute("incomingRequests", connections.findByRecipientIdOrderByCreatedAtDesc(user.getId()));
        return "profile/view";
    }

    @PostMapping("/profile/visibility")
    @org.springframework.transaction.annotation.Transactional
    String visibility(@RequestParam ProfileVisibility visibility, Principal principal, RedirectAttributes redirect) {
        UserAccount user = currentUser(principal);
        if (user.getRole() == UserRole.ADMIN) return "redirect:/";
        user.setProfileVisibility(visibility);
        redirect.addFlashAttribute("message", "프로필 공개 범위를 저장했습니다.");
        return "redirect:/profile";
    }

    @GetMapping("/profile/edit")
    String edit(Principal principal, Model model) {
        UserAccount user = currentUser(principal);
        ProfileSubmission pending = submissions.findFirstByUserIdAndStatusOrderBySubmittedAtDesc(user.getId(), ProfileReviewStatus.PENDING).orElse(null);
        if (!model.containsAttribute("profileForm")) model.addAttribute("profileForm", pending == null ? from(user) : from(pending));
        model.addAttribute("user", user);
        model.addAttribute("pending", pending);
        return "profile/form";
    }

    @PostMapping("/profile")
    String save(Principal principal, @Valid @ModelAttribute ProfileForm profileForm, BindingResult binding,
                Model model, RedirectAttributes redirect) {
        UserAccount user = currentUser(principal);
        if (user.getRole() == UserRole.ADMIN) return "redirect:/";
        String safeCss = sanitizeCss(profileForm.getCustomCss());
        if (safeCss == null) binding.rejectValue("customCss", "css.invalid", "허용된 CSS 선언만 입력할 수 있습니다.");
        if (binding.hasErrors()) { model.addAttribute("user", user); return "profile/form"; }

        ProfileSubmission submission = submissions
                .findFirstByUserIdAndStatusOrderBySubmittedAtDesc(user.getId(), ProfileReviewStatus.PENDING)
                .orElseGet(ProfileSubmission::new);
        submission.setUser(user);
        submission.setStatus(ProfileReviewStatus.PENDING);
        submission.setDisplayName(profileForm.getDisplayName().trim());
        submission.setCareerSummary(trimToNull(profileForm.getCareerSummary()));
        submission.setTechStack(trimToNull(profileForm.getTechStack()));
        submission.setInterests(trimToNull(profileForm.getInterests()));
        submission.setActivityPurposes(trimToNull(profileForm.getActivityPurposes()));
        submission.setCareerLevel(trimToNull(profileForm.getCareerLevel()));
        submission.setAvailableForRequests(profileForm.isAvailableForRequests());
        submission.setPortfolioUrl(trimToNull(profileForm.getPortfolioUrl()));
        submission.setCustomCss(safeCss);
        submissions.save(submission);
        redirect.addFlashAttribute("message", "프로필 등록을 신청했습니다. 관리자 승인 후 공개 프로필에 반영됩니다.");
        return "redirect:/profile";
    }

    private UserAccount currentUser(Principal principal) { return users.findByEmailIgnoreCase(principal.getName()).orElseThrow(); }
    private ProfileForm from(UserAccount user) {
        ProfileForm form = new ProfileForm();
        form.setDisplayName(user.getDisplayName()); form.setCareerSummary(user.getCareerSummary());
        form.setTechStack(user.getTechStack()); form.setInterests(user.getInterests());
        form.setActivityPurposes(user.getActivityPurposes()); form.setCareerLevel(user.getCareerLevel());
        form.setAvailableForRequests(user.isAvailableForRequests());
        form.setPortfolioUrl(user.getPortfolioUrl()); form.setCustomCss(user.getCustomCss());
        return form;
    }
    private ProfileForm from(ProfileSubmission s) {
        ProfileForm form = new ProfileForm();
        form.setDisplayName(s.getDisplayName()); form.setCareerSummary(s.getCareerSummary());
        form.setTechStack(s.getTechStack()); form.setInterests(s.getInterests());
        form.setActivityPurposes(s.getActivityPurposes()); form.setCareerLevel(s.getCareerLevel());
        form.setAvailableForRequests(s.isAvailableForRequests());
        form.setPortfolioUrl(s.getPortfolioUrl()); form.setCustomCss(s.getCustomCss());
        return form;
    }
    private String sanitizeCss(String raw) {
        if (raw == null || raw.isBlank()) return "";
        LinkedHashSet<String> declarations = new LinkedHashSet<>();
        for (String part : raw.split(";")) {
            if (part.isBlank()) continue;
            String[] pieces = part.split(":", 2);
            if (pieces.length != 2) return null;
            String property = pieces[0].trim().toLowerCase(Locale.ROOT);
            String value = pieces[1].trim();
            if (!ALLOWED_CSS.contains(property) || !validCssValue(property, value)) return null;
            declarations.add(property + ": " + value);
        }
        return String.join("; ", declarations);
    }
    private boolean validCssValue(String property, String value) {
        return switch (property) {
            case "color", "background-color", "border-color" -> COLOR.matcher(value).matches();
            case "border-radius", "font-size", "line-height" -> SIZE.matcher(value).matches();
            case "font-family" -> FAMILY.matcher(value).matches();
            default -> false;
        };
    }
    private String trimToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
}
