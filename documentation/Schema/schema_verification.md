BasicAuthenticationFilter
  │  Crée UsernamePasswordAuthenticationToken(email, rawPassword)
  ▼
AuthenticationManager (ProviderManager)
  │  Délègue à
  ▼
DaoAuthenticationProvider
  ├── 1. Appelle CustomUserDetailsService.loadUserByUsername(email)
  │         └──► PostgreSQL (Table utilisateurs) ──► Retourne UserDetails (hash BCrypt)
  │
  └── 2. Appelle BCryptPasswordEncoder.matches(rawPassword, hashEnBase)
            ├── Si FALSE ──► BadCredentialsException ──► HTTP 401 Unauthorized
            └── Si TRUE  ──► Crée Authentication (isAuthenticated = true)
                                └──► Stocké dans SecurityContextHolder