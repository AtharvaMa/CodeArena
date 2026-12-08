package com.example.codearena.controller;

import com.example.codearena.dto.LoginRequestDto;
import com.example.codearena.dto.RegisterRequestDto;
import com.example.codearena.entity.User;
import com.example.codearena.services.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@Valid @RequestBody RegisterRequestDto request) {
        User user = authService.register(request);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", "Registration successful! Please check your email to verify your account before signing in.");
        body.put("email", user.getEmail());
        body.put("verificationRequired", true);
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @GetMapping("/verify-email")
    public ResponseEntity<Map<String, Object>> verifyEmail(@RequestParam("token") String token) {
        authService.verifyEmail(token);
        return ResponseEntity.ok(Map.of(
                "message", "Email verified successfully! You can now sign in.",
                "verified", true
        ));
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<Map<String, Object>> resendVerification(@RequestBody Map<String, String> payload) {
        String message = authService.resendVerification(payload.get("email"));
        return ResponseEntity.ok(Map.of("message", message));
    }

    @PostMapping("/login")
    public ResponseEntity<String> login(@Valid @RequestBody LoginRequestDto request) {
        String token = authService.login(request);
        return ResponseEntity.ok(token);
    }

    @ExceptionHandler(AuthService.AuthException.class)
    public ResponseEntity<Map<String, Object>> handleAuthException(AuthService.AuthException ex) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", ex.getMessage());
        body.put("code", ex.getCode());
        if (ex.getEmail() != null) {
            body.put("email", ex.getEmail());
        }
        return ResponseEntity.status(ex.getStatus()).body(body);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationException(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(err -> err.getDefaultMessage())
                .orElse("Invalid request payload.");
        return ResponseEntity.badRequest().body(Map.of(
                "message", message,
                "code", "VALIDATION_ERROR"
        ));
    }
}
