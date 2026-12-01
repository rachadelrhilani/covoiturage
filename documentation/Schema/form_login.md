[Navigateur]                                              [Serveur Spring Boot]
     │  1. POST /login (username + password en form-data)         │
     ├───────────────────────────────────────────────────────────►│
     │                                            2. UsernamePasswordAuthenticationFilter
     │                                               ──► AuthenticationManager
     │                                               ──► DaoAuthenticationProvider
     │                                            3. Création Session HTTP + stockage
     │                                               du SecurityContext en mémoire
     │  4. HTTP 302 Redirect (/home) + Set-Cookie: JSESSIONID=XYZ │
     │◄───────────────────────────────────────────────────────────┤
     │                                                            │
     │  5. GET /api/trajets + Cookie: JSESSIONID=XYZ              │
     ├───────────────────────────────────────────────────────────►│
     │                                            6. Restaure SecurityContext depuis
     │                                               la Session (pas de ré-authentification)