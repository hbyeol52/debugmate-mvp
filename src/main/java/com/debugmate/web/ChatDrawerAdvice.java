package com.debugmate.web;

import com.debugmate.community.ProjectChat;
import com.debugmate.connection.*;
import com.debugmate.user.*;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import java.util.List;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class ChatDrawerAdvice {
    private final UserAccountRepository users;
    private final ConnectionRequestRepository rooms;
    private final ProjectChat projects;

    public ChatDrawerAdvice(UserAccountRepository users, ConnectionRequestRepository rooms, ProjectChat projects) {
        this.users = users;
        this.rooms = rooms;
        this.projects = projects;
    }

    @ModelAttribute
    void chatDrawer(Model model, Principal principal, HttpServletRequest request) {
        if (principal == null || !request.getMethod().equals("GET")
                || (request.getRequestURI().startsWith("/chat/") && !request.getRequestURI().equals("/chat/drawer"))
                || request.getRequestURI().matches(".*/projects/[0-9]+/chat")
                || request.getRequestURI().startsWith("/community/notices/")) return;
        UserAccount user = users.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null || user.getRole() == UserRole.ADMIN || user.getApprovalStatus() != ApprovalStatus.APPROVED) return;
        List<ConnectionRequest> direct = rooms.findAcceptedForUser(user.getId());
        List<ProjectChat.Room> groups = projects.rooms(user);
        String selectedProject = request.getParameter("projectChat");
        String selectedDirect = request.getParameter("chatRoom");
        String selectedRoom = null;
        String selectedType = null;
        for (ProjectChat.Room room : groups) {
            if (room.id().toString().equals(selectedProject)) {
                selectedRoom = "project-" + room.id();
                selectedType = "PROJECT";
                break;
            }
        }
        if (selectedRoom == null) {
            for (ConnectionRequest room : direct) {
                if (room.getId().toString().equals(selectedDirect)) {
                    selectedRoom = room.getId().toString();
                    selectedType = room.getType().name();
                    break;
                }
            }
        }
        model.addAttribute("chatRooms", direct);
        model.addAttribute("projectChatRooms", groups);
        model.addAttribute("chatCurrentPath", request.getRequestURI());
        model.addAttribute("chatCurrentUserId", user.getId());
        model.addAttribute("selectedChatRoom", selectedRoom);
        model.addAttribute("selectedChatType", selectedType);
        model.addAttribute("chatDrawerOpen", selectedRoom != null);
    }
}
