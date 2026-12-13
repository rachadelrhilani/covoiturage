package com.covoiturage.covoiturage_api.controller;


import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.covoiturage.covoiturage_api.dto.auth.AuthResponse;
import com.covoiturage.covoiturage_api.dto.auth.RegisterConducteurRequest;
import com.covoiturage.covoiturage_api.dto.auth.RegisterPassagerRequest;
import com.covoiturage.covoiturage_api.dto.auth.LoginRequest;
import com.covoiturage.covoiturage_api.dto.auth.RefreshRequest;
import com.covoiturage.covoiturage_api.dto.auth.TokenResponse;
import com.covoiturage.covoiturage_api.service.AuthService;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register/conducteur")
    public ResponseEntity<AuthResponse> registerConducteur(@Valid @RequestBody RegisterConducteurRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(authService.registerConducteur(request));
    }

    @PostMapping("/register/passager")
    public ResponseEntity<AuthResponse> registerPassager(@Valid @RequestBody RegisterPassagerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(authService.registerPassager(request));
    }

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ResponseEntity.ok(authService.refresh(request));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest request) {
        authService.logout(request);
        return ResponseEntity.noContent().build();
    }
}
