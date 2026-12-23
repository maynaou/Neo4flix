# Authentification à deux facteurs TOTP

La 2FA de Neo4flix utilise TOTP, c'est-à-dire un code temporaire calculé à partir
d'un secret partagé et de l'heure.

```mermaid
sequenceDiagram
    participant U as Utilisateur
    participant A as Authenticator
    participant F as Angular
    participant B as User Service

    U->>F: Ouvre /profil
    F->>B: POST /api/me/2fa/setup
    B-->>F: Secret + URI otpauth
    F->>A: Configure via QR ou secret
    U->>F: Entre le code à six chiffres
    F->>B: POST /api/me/2fa/enable
    B->>B: Vérifie HMAC-SHA1/TOTP
    U->>F: Connexion avec mot de passe
    F->>B: POST /api/auth/login avec 2FA
    B-->>F: JWT + refresh token
```

## Activation

La page profil appelle [ProfileService.ts](/home/abaid/Neo4flix/frontend/src/app/core/services/profile.service.ts)
pour préparer la 2FA :

```typescript
setupTwoFactor()
enableTwoFactor(code)
disableTwoFactor(code)
```

Le backend génère un secret aléatoire de 20 octets puis le transforme en Base32.
[ProfileService.java](/home/abaid/Neo4flix/backend/user-service/src/main/java/com/example/user_service/services/ProfileService.java)
stocke temporairement ce secret, tandis que
[TotpService.java](/home/abaid/Neo4flix/backend/user-service/src/main/java/com/example/user_service/services/TotpService.java)
construit cette URI :

```text
otpauth://totp/Neo4flix:utilisateur@example.com
  ?secret=SECRET
  &issuer=Neo4flix
  &algorithm=SHA1
  &digits=6
  &period=30
```

L'utilisateur importe cette URI dans une application authenticator ou saisit le
secret manuellement. Il confirme ensuite l'activation avec un code valide.

## Fonctionnement du code

[TotpService.java](/home/abaid/Neo4flix/backend/user-service/src/main/java/com/example/user_service/services/TotpService.java)
calcule :

```text
counter = timestamp actuel / 30 secondes
HMAC-SHA1(secret, counter sur 8 octets)
offset = dernier octet & 0x0F
code = 31 bits dynamiquement sélectionnés % 1 000 000
```

Le résultat est formaté sur exactement six chiffres.

Pour accepter un léger décalage d'horloge, la vérification compare le code avec
les périodes précédente, actuelle et suivante.

```java
for (long step = currentStep - 1;
     step <= currentStep + 1;
     step++) {
    // compare le code généré avec celui envoyé
}
```

## Connexion

[AuthService.java](/home/abaid/Neo4flix/backend/user-service/src/main/java/com/example/user_service/services/AuthService.java)
effectue d'abord `authenticationManager.authenticate()` avec le nom d'utilisateur
ou l'e-mail et le mot de passe.

Si `twoFactorEnabled` est vrai :

- sans code : réponse `TWO_FACTOR_REQUIRED`
- avec code invalide : réponse `INVALID_TWO_FACTOR_CODE`
- avec code valide : émission du JWT et du refresh token

Le champ apparaît dynamiquement dans le formulaire de
[auth.page.ts](/home/abaid/Neo4flix/frontend/src/app/features/auth/auth.page.ts).