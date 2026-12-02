package com.covoiturage.covoiturage_api.service;

import com.covoiturage.covoiturage_api.dto.auth.AuthResponse;
import com.covoiturage.covoiturage_api.dto.auth.RegisterConducteurRequest;
import com.covoiturage.covoiturage_api.dto.auth.RegisterPassagerRequest;

public interface AuthService {

    AuthResponse registerConducteur(RegisterConducteurRequest request);

    AuthResponse registerPassager(RegisterPassagerRequest request);
}