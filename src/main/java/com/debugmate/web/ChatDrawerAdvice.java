package com.debugmate.web;

import com.debugmate.connection.*;
import com.debugmate.user.*;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import java.util.*;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class ChatDrawerAdvice {
    private final UserAccountRepository users;
    private final ConnectionRequestRepository rooms;
    private final ChatMessageRepository messages;
    public ChatDrawerAdvice(UserAccountRepository users, ConnectionRequestRepository rooms, ChatMessageRepository messages) {
        this.users = users; this.rooms = rooms; this.messages = messages;
    }

    @ModelAttribute
    void chatDrawer(Model model, Principal principal, HttpServletRequest request) {
        model.addAttribute("chatRooms", List.of());
        model.addAttribute("chatMessages", Map.of());
        model.addAttribute("chatCurrentPath", request.getRequestURI());
        if (principal == null) return;
        UserAccount user = users.findByEmailIgnoreCase(principal.getName()).orElse(null);
        if (user == null || user.getRole() == UserRole.ADMIN) return;
        List<ConnectionRequest> accepted = rooms.findAcceptedForUser(user.getId());
        Map<Long, List<ChatMessage>> messageMap = new LinkedHashMap<>();
        accepted.forEach(room -> messageMap.put(room.getId(), messages.findByRoomIdOrderByCreatedAtAsc(room.getId())));
        Long selected = parseLong(request.getParameter("chatRoom"));
        boolean selectedExists = false;
        if (selected != null) for (ConnectionRequest room : accepted) if (room.getId().equals(selected)) selectedExists = true;
        if (!selectedExists) selected = null;
        model.addAttribute("chatRooms", accepted);
        model.addAttribute("chatMessages", messageMap);
        model.addAttribute("chatCurrentUserId", user.getId());
        model.addAttribute("selectedChatRoom", selected);
        ConnectionType selectedType = null;
        if (selected != null) for (ConnectionRequest room : accepted) if (room.getId().equals(selected)) selectedType = room.getType();
        model.addAttribute("selectedChatType", selectedType);
        model.addAttribute("chatDrawerOpen", selected != null);
    }

    private Long parseLong(String value) {
        try { return value == null ? null : Long.valueOf(value); }
        catch (NumberFormatException ignored) { return null; }
    }
}
