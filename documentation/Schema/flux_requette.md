Requête HTTP (GET /api/trajets)
       │
       ▼
┌──────────────────────┐
│ DelegatingFilterProxy│  (Pont entre Tomcat Servlet et Spring Context)
└──────────┬───────────┘
           ▼
┌──────────────────────┐
│   FilterChainProxy   │  (Sélectionne la SecurityFilterChain applicable)
└──────────┬───────────┘
           ▼
┌──────────────────────────────────────────────────────────┐
│                   SecurityFilterChain                    │
│  1. CorsFilter                                           │
│  2. BasicAuthenticationFilter  ──► Décode le header      │
│  3. ExceptionTranslationFilter ──► Gère 401 / 403        │
│  4. AuthorizationFilter        ──► Vérifie permitAll /   │
│                                    authenticated()       │
└──────────┬───────────────────────────────────────────────┘
           ▼ (Si authentifié et autorisé)
┌──────────────────────┐
│  DispatcherServlet   │ ──► TrajetController (@RestController)
└──────────────────────┘