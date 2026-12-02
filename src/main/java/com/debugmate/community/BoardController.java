package com.debugmate.community;

import static com.debugmate.community.CommunityAccess.*;

import jakarta.persistence.*;
import java.security.Principal;
import java.util.Locale;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/board")
@Transactional
public class BoardController {
    @PersistenceContext private EntityManager db;
    private final CommunityAccess access;
    private final CommunitySignals signals;

    public BoardController(CommunityAccess access, CommunitySignals signals) {
        this.access = access;
        this.signals = signals;
    }

    @GetMapping
    String list(@RequestParam(required = false) BoardPost.Category category,
                @RequestParam(required = false) BoardPost.Topic topic,
                @RequestParam(defaultValue = "") String q, Model model) {
        model.addAttribute("posts", db.createQuery("""
                select p from BoardPost p where p.hidden = false and (:category is null or p.category = :category)
                and (:topic is null or p.topic = :topic)
                and (lower(p.title) like :q or lower(p.content) like :q) order by p.id desc
                """, BoardPost.class).setParameter("category", category)
                .setParameter("topic", topic).setParameter("q", "%" + input(q, 100).toLowerCase(Locale.ROOT) + "%").getResultList());
        model.addAttribute("category", category);
        model.addAttribute("topic", topic);
        model.addAttribute("q", q);
        return "community/board";
    }

    @GetMapping("/{id}")
    String post(@PathVariable Long id, Principal principal, Model model) {
        BoardPost post = visible(id);
        model.addAttribute("post", post);
        model.addAttribute("ownPost", post.author.getId().equals(access.user(principal).getId()));
        model.addAttribute("viewerId", access.user(principal).getId());
        model.addAttribute("comments", db.createQuery("""
                select c from BoardComment c where c.post.id = :id and c.hidden = false order by c.id
                """, BoardComment.class).setParameter("id", id).getResultList());
        return "community/post";
    }

    @PostMapping("/save")
    String save(@RequestParam(required = false) Long id, @RequestParam BoardPost.Category category,
                @RequestParam(required = false) BoardPost.Topic topic,
                @RequestParam String title, @RequestParam String content, Principal principal) {
        var author = access.member(principal);
        BoardPost post = id == null ? new BoardPost() : locked(id);
        require(id == null || post.author.getId().equals(author.getId()));
        post.author = author;
        if (id != null && post.category == BoardPost.Category.SUGGESTION && post.adminReply != null) {
            valid(category == BoardPost.Category.SUGGESTION, "답변을 받은 건의의 게시판은 변경할 수 없습니다.");
        }
        post.category = category;
        post.topic = category == BoardPost.Category.DEVELOPMENT ? topic : null;
        if (category == BoardPost.Category.SUGGESTION && post.suggestionStatus == null) {
            post.suggestionStatus = BoardPost.SuggestionStatus.OPEN;
        }
        post.title = required(title, 120);
        post.content = required(content, 5000);
        if (id == null) {
            db.persist(post);
            signals.developerActivity(author.getId(), author.getDisplayName() + " 님이 글을 작성했습니다.", "/board/" + post.id);
        }
        return "redirect:/board/" + post.id;
    }

    @PostMapping("/{id}/delete")
    String delete(@PathVariable Long id, Principal principal) {
        BoardPost post = locked(id);
        require(post.author.getId().equals(access.member(principal).getId()));
        post.hidden = true;
        return "redirect:/board";
    }

    @PostMapping("/{id}/comments")
    String comment(@PathVariable Long id, @RequestParam String content, Principal principal) {
        BoardPost post = locked(id);
        BoardComment comment = new BoardComment();
        comment.post = post;
        comment.author = access.member(principal);
        comment.content = required(content, 1000);
        db.persist(comment);
        if (!post.author.getId().equals(comment.author.getId())) {
            signals.notify(post.author.getId(), "게시글에 새 댓글이 달렸습니다.", "/board/" + id);
        }
        return "redirect:/board/" + id;
    }

    @PostMapping("/{id}/comments/{commentId}/delete")
    String deleteComment(@PathVariable Long id, @PathVariable Long commentId, Principal principal) {
        locked(id);
        BoardComment comment = found(db.find(BoardComment.class, commentId));
        require(comment.post.id.equals(id) && comment.author.getId().equals(access.member(principal).getId()));
        comment.hidden = true;
        return "redirect:/board/" + id;
    }

    private BoardPost visible(Long id) {
        BoardPost post = found(db.find(BoardPost.class, id));
        return post.hidden ? found(null) : post;
    }

    private BoardPost locked(Long id) {
        BoardPost post = found(db.find(BoardPost.class, id, LockModeType.PESSIMISTIC_WRITE));
        return post.hidden ? found(null) : post;
    }
}
