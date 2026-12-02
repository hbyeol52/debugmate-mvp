package com.debugmate.web;

import com.debugmate.connection.*;
import com.debugmate.user.*;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/chat")
public class ChatController {
    private final ConnectionRequestRepository rooms;
    private final ChatMessageRepository messages;
    private final UserAccountRepository users;
    public ChatController(ConnectionRequestRepository rooms, ChatMessageRepository messages, UserAccountRepository users) {
        this.rooms = rooms; this.messages = messages; this.users = users;
    }

    @PostMapping("/{roomId}/messages")
    String send(@PathVariable Long roomId, @RequestParam String content,
                @RequestParam(defaultValue = "/") String returnTo, Principal principal) {
        UserAccount sender = users.findByEmailIgnoreCase(principal.getName()).orElseThrow();
        ConnectionRequest room = rooms.findById(roomId).orElseThrow();
        boolean participant = room.getRequester().getId().equals(sender.getId()) || room.getRecipient().getId().equals(sender.getId());
        if (!participant || room.getStatus() != ConnectionStatus.ACCEPTED) throw new IllegalArgumentException("대화방 접근 권한이 없습니다.");
        String trimmed = content == null ? "" : content.trim();
        if (!trimmed.isEmpty()) {
            ChatMessage message = new ChatMessage();
            message.setRoom(room); message.setSender(sender);
            message.setContent(trimmed.length() > 1000 ? trimmed.substring(0, 1000) : trimmed);
            messages.save(message);
        }
        String safePath = returnTo.startsWith("/") && !returnTo.startsWith("//") ? returnTo : "/";
        return "redirect:" + safePath + (safePath.contains("?") ? "&" : "?") + "chatRoom=" + roomId;
    }
}
