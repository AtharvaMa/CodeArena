package com.example.codearena.services;

import com.example.codearena.dto.LoginRequestDto;
import com.example.codearena.dto.RegisterRequestDto;
import com.example.codearena.entity.Role;
import com.example.codearena.entity.User;
import com.example.codearena.entity.VerificationToken;
import com.example.codearena.repository.UserRepository;
import com.example.codearena.repository.VerificationTokenRepository;
import com.example.codearena.security.JwtService;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Handles user registration, email verification, token resend, and login checks.
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final VerificationTokenRepository verificationTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final EmailService emailService;

    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    @Value("${app.verification.token-expiration-hours:24}")
    private long tokenExpirationHours;

    @Transactional
    public User register(RegisterRequestDto request) {
        String username = request.getUsername().trim();
        String email = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByUsername(username)) {
            throw new AuthException(HttpStatus.CONFLICT, "USERNAME_TAKEN", "Username is already taken.", null);
        }
        if (userRepository.existsByEmail(email)) {
            throw new AuthException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "An account with this email already exists.", email);
        }

        User user = User.builder()
                .name(request.getName().trim())
                .username(username)
                .email(email)
                .password(passwordEncoder.encode(request.getPassword()))
                .role(Role.USER)
                .rating(0)
                .emailVerified(false)
                .createdAt(LocalDateTime.now())
                .build();

        User savedUser = userRepository.save(user);
        createAndSendVerificationToken(savedUser);
        return savedUser;
    }

    @Transactional
    public void verifyEmail(String token) {
        if (token == null || token.isBlank()) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "INVALID_TOKEN", "Verification token is missing.", null);
        }

        VerificationToken verificationToken = verificationTokenRepository.findByToken(token.trim())
                .orElseThrow(() -> new AuthException(
                        HttpStatus.BAD_REQUEST,
                        "INVALID_TOKEN",
                        "Invalid or already used verification link.",
                        null
                ));

        if (verificationToken.isExpired()) {
            String email = verificationToken.getUser().getEmail();
            verificationTokenRepository.delete(verificationToken);
            throw new AuthException(
                    HttpStatus.BAD_REQUEST,
                    "TOKEN_EXPIRED",
                    "Verification link has expired. Please request a new one.",
                    email
            );
        }

        User user = verificationToken.getUser();
        user.setEmailVerified(true);
        userRepository.save(user);
        verificationTokenRepository.deleteByUser(user);
    }

    @Transactional
    public String resendVerification(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "EMAIL_REQUIRED", "Email address is required.", null);
        }

        String email = rawEmail.trim().toLowerCase();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new AuthException(
                        HttpStatus.NOT_FOUND,
                        "USER_NOT_FOUND",
                        "No account found with that email address.",
                        email
                ));

        if (user.isEmailVerified()) {
            return "Your email is already verified. You can sign in now.";
        }

        verificationTokenRepository.deleteByUser(user);
        createAndSendVerificationToken(user);
        return "Verification email sent. Please check your inbox.";
    }

    public String login(LoginRequestDto request) {
        User existingUser = userRepository.findByUsername(request.getUsername().trim())
                .orElseThrow(() -> new AuthException(
                        HttpStatus.UNAUTHORIZED,
                        "INVALID_CREDENTIALS",
                        "Invalid username or password.",
                        null
                ));

        if (!passwordEncoder.matches(request.getPassword(), existingUser.getPassword())) {
            throw new AuthException(
                    HttpStatus.UNAUTHORIZED,
                    "INVALID_CREDENTIALS",
                    "Invalid username or password.",
                    null
            );
        }

        if (!existingUser.isEmailVerified()) {
            throw new AuthException(
                    HttpStatus.FORBIDDEN,
                    "EMAIL_NOT_VERIFIED",
                    "Please verify your email address before signing in.",
                    existingUser.getEmail()
            );
        }

        return jwtService.generateToken(existingUser.getUsername());
    }

    private void createAndSendVerificationToken(User user) {
        String token = UUID.randomUUID().toString();
        VerificationToken verificationToken = VerificationToken.builder()
                .token(token)
                .user(user)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(tokenExpirationHours))
                .build();

        verificationTokenRepository.save(verificationToken);

        String baseUrl = frontendUrl.endsWith("/")
                ? frontendUrl.substring(0, frontendUrl.length() - 1)
                : frontendUrl;
        String verificationUrl = baseUrl + "/verify-email?token=" + token;

        emailService.sendVerificationEmail(user.getEmail(), user.getName(), verificationUrl);
    }

    @Getter
    public static class AuthException extends RuntimeException {
        private final HttpStatus status;
        private final String code;
        private final String email;

        public AuthException(HttpStatus status, String code, String message, String email) {
            super(message);
            this.status = status;
            this.code = code;
            this.email = email;
        }
    }
}
