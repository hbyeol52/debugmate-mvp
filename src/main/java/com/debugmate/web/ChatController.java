package com.debugmate.web;

import static com.debugmate.community.CommunityAccess.*;

import com.debugmate.community.CommunityAccess;
import com.debugmate.community.CommunitySignals;
import com.debugmate.connection.*;
import com.debugmate.user.UserAccount;
import jakarta.persistence.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@Controller
@RequestMapping("/chat")
@Transactional
public class ChatController {
    private static final long FILE_LIMIT = 5 * 1024 * 1024;
    @PersistenceContext private EntityManager db;
    private final CommunityAccess access;
    private final CommunitySignals signals;

    public ChatController(CommunityAccess access, CommunitySignals signals) {
        this.access = access;
        this.signals = signals;
    }

    public record Message(Long id, Long senderId, String sender, String content, LocalDateTime sentAt,
                          boolean read, String attachment, boolean announcement, int readers) {}

    @GetMapping("/drawer")
    String drawer(Principal principal) {
        access.member(principal);
        return "fragments/community-chat :: drawer";
    }

    @GetMapping("/{roomId}/messages")
    @ResponseBody
    List<Message> list(@PathVariable Long roomId, Principal principal) {
        UserAccount user = access.member(principal);
        participant(roomId, user, LockModeType.NONE);
        return db.createQuery("select m from ChatMessage m where m.room.id = :room order by m.id desc", ChatMessage.class)
                .setParameter("room", roomId).setMaxResults(100).getResultList().stream()
                .map(m -> new Message(m.getId(), m.getSender().getId(), m.getSender().getDisplayName(), m.getContent(),
                        m.getCreatedAt(), m.getReadAt() != null, m.getAttachmentName(), false, 0))
                .sorted(java.util.Comparator.comparing(Message::id)).toList();
    }

    @PostMapping("/{roomId}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void read(@PathVariable Long roomId, @RequestParam Long through, Principal principal) {
        UserAccount user = access.member(principal);
        ConnectionRequest room = participant(roomId, user, LockModeType.PESSIMISTIC_WRITE);
        int updated = db.createQuery("""
                update ChatMessage m set m.readAt = :now where m.room.id = :room and m.sender.id != :user
                and m.id <= :through and m.readAt is null
                """).setParameter("now", LocalDateTime.now()).setParameter("room", roomId)
                .setParameter("user", user.getId()).setParameter("through", through).executeUpdate();
        if (updated > 0) signals.chatChanged(other(room, user), roomId.toString());
    }

    @PostMapping("/{roomId}/messages")
    String send(@PathVariable Long roomId, @RequestParam(defaultValue = "") String content,
                @RequestParam(required = false) MultipartFile file,
                @RequestParam(defaultValue = "/") String returnTo, Principal principal) throws IOException {
        UserAccount sender = access.member(principal);
        ConnectionRequest room = participant(roomId, sender, LockModeType.PESSIMISTIC_WRITE);
        String trimmed = input(content, 1000);
        boolean attached = file != null && !file.isEmpty();
        valid(!trimmed.isEmpty() || attached, "메시지 또는 첨부 파일을 선택해 주세요.");
        ChatMessage message = new ChatMessage();
        message.setRoom(room);
        message.setSender(sender);
        message.setContent(trimmed);
        if (attached) {
            valid(file.getSize() <= FILE_LIMIT, "파일은 최대 5MB까지 첨부할 수 있습니다.");
            String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().replace('\\', '/');
            name = name.substring(name.lastIndexOf('/') + 1).replaceAll("\\p{Cntrl}", "");
            String lower = name.toLowerCase(Locale.ROOT);
            valid(lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                    || lower.endsWith(".pdf") || lower.endsWith(".txt"), "PNG, JPEG, PDF, TXT 파일을 첨부할 수 있습니다.");
            message.setAttachmentName(required(name, 180));
        }
        db.persist(message);
        if (attached) {
            ChatAttachment attachment = new ChatAttachment();
            attachment.message = message;
            attachment.filename = message.getAttachmentName();
            attachment.contents = file.getBytes();
            db.persist(attachment);
        }
        signals.notify(other(room, sender), "새 1:1 메시지가 도착했습니다.", "/profile?chatRoom=" + roomId);
        signals.chatChanged(other(room, sender), roomId.toString());
        String path = returnTo.startsWith("/") && !returnTo.startsWith("//")
                && !returnTo.contains("\\") && returnTo.indexOf('%') < 0
                && returnTo.indexOf('\r') < 0 && returnTo.indexOf('\n') < 0 ? returnTo : "/";
        return "redirect:" + path + (path.contains("?") ? "&" : "?") + "chatRoom=" + roomId;
    }

    @GetMapping("/{roomId}/files/{messageId}")
    ResponseEntity<byte[]> download(@PathVariable Long roomId, @PathVariable Long messageId, Principal principal) {
        participant(roomId, access.member(principal), LockModeType.NONE);
        ChatAttachment attachment = found(db.find(ChatAttachment.class, messageId));
        require(attachment.message.getRoom().getId().equals(roomId));
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM).cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(attachment.filename, StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff").body(attachment.contents);
    }

    private ConnectionRequest participant(Long id, UserAccount user, LockModeType lock) {
        ConnectionRequest room = found(db.find(ConnectionRequest.class, id, lock));
        require(room.getStatus() == ConnectionStatus.ACCEPTED
                && (room.getRequester().getId().equals(user.getId()) || room.getRecipient().getId().equals(user.getId())));
        return room;
    }

    private Long other(ConnectionRequest room, UserAccount user) {
        return room.getRequester().getId().equals(user.getId()) ? room.getRecipient().getId() : room.getRequester().getId();
    }
}
