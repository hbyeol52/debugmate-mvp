package com.debugmate.user;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("preview")
public class SampleAccountInitializer implements CommandLineRunner {
    public static final String SENIOR_EMAIL = "senior@codemate.test";
    public static final String JUNIOR_EMAIL = "junior@codemate.test";
    private static final String PASSWORD = "asdf1234";

    private final UserAccountRepository users;
    private final PasswordEncoder encoder;

    public SampleAccountInitializer(UserAccountRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @Override
    public void run(String... args) {
        if (!users.existsByEmailIgnoreCase(SENIOR_EMAIL)) users.save(senior());
        if (!users.existsByEmailIgnoreCase(JUNIOR_EMAIL)) users.save(junior());
    }

    private UserAccount senior() {
        UserAccount user = base("김시니어", SENIOR_EMAIL, UserRole.SENIOR);
        user.setCareerSummary("백엔드 개발 9년 차입니다. 대규모 트래픽과 안정적인 API 설계 경험을 바탕으로 코드 리뷰와 커리어 멘토링을 돕고 있습니다.");
        user.setTechStack("Java, Spring Boot, MySQL, Redis, AWS");
        user.setInterests("백엔드 아키텍처, 성능 최적화, 코드 리뷰");
        user.setActivityPurposes("커피챗, 멘토링, 코드 리뷰");
        user.setCareerLevel("SENIOR");
        user.setPortfolioUrl("https://github.com/");
        user.setCustomCss("background-color: #eef6ff; color: #17375e; border-color: #a8c8ef; border-radius: 24px");
        return user;
    }

    private UserAccount junior() {
        UserAccount user = base("이주니어", JUNIOR_EMAIL, UserRole.JUNIOR);
        user.setCareerSummary("Spring Boot로 서비스를 만들며 성장 중인 주니어 개발자입니다. 실제 프로젝트 경험과 문제 해결 기록을 꾸준히 쌓고 있습니다.");
        user.setTechStack("Java, Spring Boot, Thymeleaf, MySQL, Git");
        user.setInterests("백엔드, 사이드 프로젝트, 테스트 자동화");
        user.setActivityPurposes("오류 해결 도움, 커피챗, 프로젝트");
        user.setCareerLevel("JUNIOR");
        user.setPortfolioUrl("https://github.com/");
        user.setCustomCss("background-color: #f3fff8; color: #164a38; border-color: #9ed9bf; border-radius: 24px");
        return user;
    }

    private UserAccount base(String name, String email, UserRole role) {
        UserAccount user = new UserAccount();
        user.setDisplayName(name);
        user.setEmail(email);
        user.setPasswordHash(encoder.encode(PASSWORD));
        user.setRole(role);
        user.setApprovalStatus(ApprovalStatus.APPROVED);
        user.setProfileCompleted(true);
        user.setProfilePromptShown(true);
        user.setAvailableForRequests(true);
        return user;
    }
}
