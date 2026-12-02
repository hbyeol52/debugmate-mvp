package com.debugmate.community;

import com.debugmate.user.*;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class CommunityAccess {
    private final UserAccountRepository users;

    public CommunityAccess(UserAccountRepository users) {
        this.users = users;
    }

    public UserAccount user(Principal principal) {
        if (principal == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return users.findByEmailIgnoreCase(principal.getName()).orElseThrow();
    }

    public UserAccount member(Principal principal) {
        UserAccount account = user(principal);
        require(account.getRole() != UserRole.ADMIN && account.getApprovalStatus() == ApprovalStatus.APPROVED);
        return account;
    }

    public static void require(boolean allowed) {
        if (!allowed) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    public static void valid(boolean valid, String message) {
        if (!valid) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    public static String input(String value, int max) {
        String trimmed = value == null ? "" : value.strip();
        valid(trimmed.length() <= max, "입력 허용 길이를 초과했습니다.");
        return trimmed;
    }

    public static String required(String value, int max) {
        String trimmed = input(value, max);
        valid(!trimmed.isBlank(), "필수 내용을 입력해 주세요.");
        return trimmed;
    }

    public static <T> T found(T value) {
        if (value == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return value;
    }
}
