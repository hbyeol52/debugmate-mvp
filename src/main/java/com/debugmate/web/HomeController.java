package com.debugmate.web;

import com.debugmate.errorcase.*;
import com.debugmate.user.UserAccount;
import com.debugmate.user.UserAccountRepository;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class HomeController {
    private final ErrorCaseService service;
    private final UserAccountRepository users;

    public HomeController(ErrorCaseService service, UserAccountRepository users) {
        this.service = service;
        this.users = users;
    }

    @InitBinder("errorCase")
    void bindErrorCase(WebDataBinder binder) {
        binder.setAllowedFields("title", "language", "framework", "sourceCode", "errorLog", "previousAttempts");
    }

    private UserAccount currentUser(Principal principal) {
        return users.findByEmailIgnoreCase(principal.getName()).orElseThrow();
    }

    @GetMapping("/")
    String dashboard(Model model) {
        model.addAttribute("total", service.countAll());
        model.addAttribute("resolved", service.countResolved());
        model.addAttribute("reviewRequired", service.countReviewRequired());
        model.addAttribute("recentCases", service.findAll(null).stream().limit(5).toList());
        return "dashboard";
    }

    @GetMapping("/errors/new")
    String createForm(Model model) {
        if (!model.containsAttribute("errorCase")) model.addAttribute("errorCase", new ErrorCase());
        return "error-form";
    }

    @PostMapping("/errors")
    String create(@Valid @ModelAttribute ErrorCase errorCase, BindingResult bindingResult, Principal principal, RedirectAttributes redirect) {
        if (bindingResult.hasErrors()) return "error-form";
        ErrorCase saved = service.save(errorCase, currentUser(principal).getId());
        redirect.addFlashAttribute("message", "오류 기록을 저장했습니다. AI 분석은 아직 연결되지 않았습니다.");
        return "redirect:/errors/" + saved.getId();
    }

    @GetMapping("/errors")
    String history(@RequestParam(required = false) String query, Model model) {
        model.addAttribute("cases", service.findAll(query));
        model.addAttribute("query", query);
        return "error-list";
    }

    @GetMapping("/errors/{id}")
    String detail(@PathVariable Long id, Principal principal, Model model) {
        ErrorCase errorCase = service.find(id);
        model.addAttribute("errorCase", errorCase);
        model.addAttribute("canUpdateStatus", errorCase.isAuthoredBy(currentUser(principal).getId()));
        model.addAttribute("statuses", ErrorStatus.values());
        model.addAttribute("replies", service.findReplies(id));
        model.addAttribute("replyMaxLength", ErrorReply.MAX_LENGTH);
        return "error-detail";
    }

    @PostMapping("/errors/{id}/replies")
    String addReply(@PathVariable Long id, @RequestParam(defaultValue = "") String content,
                    Principal principal, RedirectAttributes redirect) {
        String reply = content.strip();
        if (reply.isBlank() || reply.length() > ErrorReply.MAX_LENGTH) {
            redirect.addFlashAttribute("replyError", "답변을 1자 이상 1,000자 이하로 입력해 주세요.");
        } else {
            service.addReply(id, currentUser(principal), reply);
            redirect.addFlashAttribute("replyMessage", "답변을 등록했습니다.");
        }
        return "redirect:/errors/" + id + "#replies";
    }

    @PostMapping("/errors/{id}/status")
    String updateStatus(@PathVariable Long id, @RequestParam ErrorStatus status, Principal principal, RedirectAttributes redirect) {
        service.updateStatus(id, status, currentUser(principal).getId());
        redirect.addFlashAttribute("message", "상태를 변경했습니다.");
        return "redirect:/errors/" + id;
    }

    @PostMapping("/errors/{id}/delete")
    String delete(@PathVariable Long id, RedirectAttributes redirect) {
        service.delete(id);
        redirect.addFlashAttribute("message", "오류 게시글을 삭제했습니다.");
        return "redirect:/errors";
    }

    @GetMapping("/about") String about() { return "about"; }
}
