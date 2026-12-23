# Authentification JWT

Neo4flix utilise des access tokens JWT courts et des refresh tokens réutilisés
pour renouveler la session.

```mermaid
sequenceDiagram
    participant B as Navigateur
    participant G as API Gateway
    participant U as User Service
    participant N as Neo4j

    B->>G: POST /api/auth/login
    G->>U: Route via Eureka
    U->>N: Charge l'utilisateur
    U->>U: Vérifie le mot de passe et la 2FA
    U-->>B: JWT + refresh token
    B->>G: API protégée avec Bearer JWT
    G-->>B: Réponse
    B->>G: POST /api/auth/refresh
    G->>U: Vérifie le refresh token
    U-->>B: Nouveau JWT + nouveau refresh token
```

## Inscription

[AuthController.java](/home/abaid/Neo4flix/backend/user-service/src/main/java/com/example/user_service/web/AuthController.java)
expose `POST /api/auth/register`.
[AuthService.java](/home/abaid/Neo4flix/backend/user-service/src/main/java/com/example/user_service/services/AuthService.java)
applique `PasswordPolicy`, normalise l'identifiant et l'e-mail, puis encode le mot
de passe avec `PasswordEncoder`.

La politique exige au moins 12 caractères avec :

- une lettre minuscule
- une lettre majuscule
- un chiffre
- un caractère spécial

La validation est centralisée dans
[PasswordPolicy.java](/home/abaid/Neo4flix/backend/user-service/src/main/java/com/example/user_service/security/PasswordPolicy.java).

## Connexion

Après la vérification du mot de passe, le backend vérifie éventuellement le code
TOTP. Il produit ensuite un JWT signé RSA avec une durée de vie de cinq minutes :

```java
.subject(subject)
.issuer("security-service")
.issuedAt(now)
.expiresAt(now.plus(5, ChronoUnit.MINUTES))
.claim("scope", scopes)
```

Ce code se trouve dans
[TokenService.java](/home/abaid/Neo4flix/backend/user-service/src/main/java/com/example/user_service/services/TokenService.java).

## Refresh token

Le refresh token n'est pas enregistré en clair dans Neo4j. Le backend :

1. génère 32 octets avec `SecureRandom`
2. les encode en Base64 URL
3. calcule un SHA-256
4. stocke uniquement le hash
5. retourne la valeur brute au navigateur

L'expiration est fixée à sept jours.

```java
RefreshToken refreshToken = RefreshToken.builder()
        .userId(userId)
        .tokenHash(hashToken(rawToken))
        .expiryDate(Instant.now().plus(REFRESH_TOKEN_DAYS, ChronoUnit.DAYS))
        .build();
```

Lors du refresh, le JWT est renouvelé et l'ancien refresh token est supprimé,
le nouveau étant enregistré. Cela fournit une rotation simple.

## Frontend

[AuthService.ts](/home/abaid/Neo4flix/frontend/src/app/core/services/auth.service.ts)
conserve la session dans `sessionStorage`, décode le JWT pour extraire `sub`,
`scope` et `exp`, puis planifie le renouvellement 15 secondes avant expiration.

L'intercepteur en
[auth.interceptor.ts](/home/abaid/Neo4flix/frontend/src/app/core/interceptors/auth.interceptor.ts)
ajoute le Bearer token et appelle `refresh()` lors d'une réponse HTTP 401.

## Session stateless

Le backend ne garde pas la session utilisateur en mémoire. Chaque requête porte
son JWT ou son refresh token. Cela réduit les dépendances serveur tout en
permettant une révocation du refresh token à la déconnexion.