package com.example.codearena.services;

import com.example.codearena.dto.LoginRequestDto;
import com.example.codearena.dto.RegisterRequestDto;
import com.example.codearena.entity.Role;
import com.example.codearena.entity.User;
import com.example.codearena.entity.VerificationToken;
import com.example.codearena.repository.UserRepository;
import com.example.codearena.repository.VerificationTokenRepository;
import com.example.codearena.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for AuthService email verification flow using lightweight in-memory repositories.
 */
class AuthServiceTest {

    private Map<String, User> usersByUsername;
    private Map<String, User> usersByEmail;
    private Map<String, VerificationToken> tokensByValue;
    private List<String> sentEmails;
    private List<String> sentLinks;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        usersByUsername = new HashMap<>();
        usersByEmail = new HashMap<>();
        tokensByValue = new HashMap<>();
        sentEmails = new ArrayList<>();
        sentLinks = new ArrayList<>();

        UserRepository userRepo = (UserRepository) Proxy.newProxyInstance(
                UserRepository.class.getClassLoader(),
                new Class<?>[]{UserRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "existsByUsername" -> usersByUsername.containsKey(args[0]);
                    case "existsByEmail" -> usersByEmail.containsKey(args[0]);
                    case "findByUsername" -> Optional.ofNullable(usersByUsername.get(args[0]));
                    case "findByEmail" -> Optional.ofNullable(usersByEmail.get(args[0]));
                    case "save" -> {
                        User u = (User) args[0];
                        if (u.getId() == null) {
                            u.setId((long) (usersByUsername.size() + 1));
                        }
                        usersByUsername.put(u.getUsername(), u);
                        usersByEmail.put(u.getEmail(), u);
                        yield u;
                    }
                    default -> throw new UnsupportedOperationException("Unexpected call: " + method.getName());
                }
        );

        VerificationTokenRepository tokenRepo = (VerificationTokenRepository) Proxy.newProxyInstance(
                VerificationTokenRepository.class.getClassLoader(),
                new Class<?>[]{VerificationTokenRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "findByToken" -> Optional.ofNullable(tokensByValue.get(args[0]));
                    case "save" -> {
                        VerificationToken t = (VerificationToken) args[0];
                        tokensByValue.put(t.getToken(), t);
                        yield t;
                    }
                    case "delete" -> {
                        VerificationToken t = (VerificationToken) args[0];
                        tokensByValue.remove(t.getToken());
                        yield null;
                    }
                    case "deleteByUser" -> {
                        User u = (User) args[0];
                        tokensByValue.values().removeIf(t -> t.getUser().getUsername().equals(u.getUsername()));
                        yield null;
                    }
                    default -> throw new UnsupportedOperationException("Unexpected call: " + method.getName());
                }
        );

        PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
        JwtService jwtService = new JwtService();

        @SuppressWarnings("unchecked")
        ObjectProvider<JavaMailSender> emptyProvider = (ObjectProvider<JavaMailSender>) Proxy.newProxyInstance(
                ObjectProvider.class.getClassLoader(),
                new Class<?>[]{ObjectProvider.class},
                (proxy, method, args) -> null
        );

        EmailService emailService = new EmailService(emptyProvider) {
            @Override
            public void sendVerificationEmail(String toEmail, String name, String verificationUrl) {
                sentEmails.add(toEmail);
                sentLinks.add(verificationUrl);
            }
        };

        authService = new AuthService(userRepo, tokenRepo, passwordEncoder, jwtService, emailService);
        ReflectionTestUtils.setField(authService, "frontendUrl", "http://localhost:5173");
        ReflectionTestUtils.setField(authService, "tokenExpirationHours", 24L);
    }

    @Test
    void registerCreatesUnverifiedUserAndBlocksLoginUntilVerified() {
        RegisterRequestDto reg = new RegisterRequestDto();
        reg.setName("Alice");
        reg.setUsername("alice");
        reg.setEmail("Alice@Example.com");
        reg.setPassword("secret123");

        User saved = authService.register(reg);

        assertFalse(saved.isEmailVerified());
        assertEquals("alice@example.com", saved.getEmail());
        assertEquals(Role.USER, saved.getRole());
        assertEquals(1, sentEmails.size());
        assertEquals(1, tokensByValue.size());
        String token = tokensByValue.keySet().iterator().next();
        assertEquals("http://localhost:5173/verify-email?token=" + token, sentLinks.get(0));

        // Login before verifying must fail with 403 EMAIL_NOT_VERIFIED
        LoginRequestDto loginReq = new LoginRequestDto();
        loginReq.setUsername("alice");
        loginReq.setPassword("secret123");

        AuthService.AuthException ex = assertThrows(
                AuthService.AuthException.class,
                () -> authService.login(loginReq)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals("EMAIL_NOT_VERIFIED", ex.getCode());

        // Verify email and confirm token is consumed and login succeeds
        authService.verifyEmail(token);
        assertTrue(usersByUsername.get("alice").isEmailVerified());
        assertTrue(tokensByValue.isEmpty());

        String jwt = authService.login(loginReq);
        assertNotNull(jwt);
        assertFalse(jwt.isBlank());
    }

    @Test
    void verifyEmailRejectsExpiredTokenAndResendIssuesFreshToken() {
        RegisterRequestDto reg = new RegisterRequestDto();
        reg.setName("Bob");
        reg.setUsername("bob");
        reg.setEmail("bob@example.com");
        reg.setPassword("secret123");
        authService.register(reg);

        String originalToken = tokensByValue.keySet().iterator().next();
        tokensByValue.get(originalToken).setExpiresAt(LocalDateTime.now().minusMinutes(1));

        AuthService.AuthException ex = assertThrows(
                AuthService.AuthException.class,
                () -> authService.verifyEmail(originalToken)
        );
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals("TOKEN_EXPIRED", ex.getCode());
        assertFalse(usersByUsername.get("bob").isEmailVerified());

        String msg = authService.resendVerification("bob@example.com");
        assertTrue(msg.contains("Verification email sent"));
        assertEquals(1, tokensByValue.size());
        String newToken = tokensByValue.keySet().iterator().next();
        assertNotEquals(originalToken, newToken);

        authService.verifyEmail(newToken);
        assertTrue(usersByUsername.get("bob").isEmailVerified());
    }
}
