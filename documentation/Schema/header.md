[Client : Postman / cURL]                                   [Backend Spring Boot]
  Identifiants : ali@gmail.com : pass1234
        │
        ▼ Encodage Base64 (Réversible, PAS chiffré !)
  Header : Authorization: Basic YWxpQGdtYWlsLmNvbTpwYXNzMTIzNA==
        │
        ├────────────────── Requête HTTP (via HTTPS) ──────────────────►│
        │                                                               ▼
        │                                              1. BasicAuthenticationFilter
        │                                                 extrait & décode le Base64
        │                                              2. Vérification BCrypt en DB
        │                                              3. Accès au Controller autorisé
        │◄───────────────── HTTP 200 OK (JSON) ─────────────────────────┤