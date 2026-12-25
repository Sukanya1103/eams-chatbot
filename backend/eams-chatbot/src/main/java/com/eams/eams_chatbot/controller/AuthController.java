package com.eams.eams_chatbot.controller;

import com.eams.eams_chatbot.dto.request.ForgotPasswordRequest;
import com.eams.eams_chatbot.dto.request.LoginRequest;
import com.eams.eams_chatbot.dto.request.ResetPasswordRequest;
import com.eams.eams_chatbot.dto.response.LoginResponse;
import com.eams.eams_chatbot.service.AuthService;
import com.eams.eams_chatbot.service.PasswordResetService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final PasswordResetService passwordResetService;

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        passwordResetService.requestForgotPassword(request.getEmail());
        return ResponseEntity.ok(Map.of(
                "message", "If an active account exists for that email, a password reset link has been sent."
        ));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordResetService.resetPassword(request.getToken(), request.getNewPassword());
        return ResponseEntity.ok(Map.of(
                "message", "Your password has been updated successfully. You can now sign in."
        ));
    }
}
