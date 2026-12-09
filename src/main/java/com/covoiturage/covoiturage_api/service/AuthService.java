package com.covoiturage.covoiturage_api.service;

import com.covoiturage.covoiturage_api.dto.auth.AuthResponse;
import com.covoiturage.covoiturage_api.dto.auth.RegisterConducteurRequest;
import com.covoiturage.covoiturage_api.dto.auth.RegisterPassagerRequest;
import com.covoiturage.covoiturage_api.dto.auth.LoginRequest;
import com.covoiturage.covoiturage_api.dto.auth.RefreshRequest;
import com.covoiturage.covoiturage_api.dto.auth.TokenResponse;

public interface AuthService {

    AuthResponse registerConducteur(RegisterConducteurRequest request);

    AuthResponse registerPassager(RegisterPassagerRequest request);

    TokenResponse login(LoginRequest request);
    TokenResponse refresh(RefreshRequest request);
    void logout(RefreshRequest request);
}
