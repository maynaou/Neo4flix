# API Gateway

La passerelle Spring Cloud Gateway est l'unique point d'entrée HTTP du backend
tel que prévu par Docker Compose. Elle reçoit les appels du frontend puis les
redirige vers les services enregistrés dans Eureka.

```mermaid
flowchart LR
    F[Angular] -->|Authorization: Bearer JWT| G[API Gateway :8888]
    G -->|JWT valide| U[User Service]
    G -->|JWT valide| M[Movie Service]
    G -->|JWT valide| R[Rating Service]
    G -->|X-User-Id + X-User-Role| U
    G -->|X-User-Id + X-User-Role| M
    G -->|X-User-Id + X-User-Role| R
```

## Routage

Les quatre principaux types de route sont définis dans
[application.yml](/home/abaid/Neo4flix/backend/api-gateway/src/main/resources/application.yml):

| Préfixe | Service |
|---|---|
| `/api/auth/**` | User |
| `/api/me/**` | User |
| `/api/movie/**` | Movie |
| `/api/rating/**` | Rating |

Les routes utilisent des noms Eureka plutôt que les adresses Docker directes :

```yaml
uri: lb://MOVIE-SERVICE
```

## Validation du JWT

[SecurityConfig.java](/home/abaid/Neo4flix/backend/api-gateway/src/main/java/com/example/api_gateway/config/SecurityConfig.java)
configure Spring comme OAuth2 Resource Server :

- `/api/auth/**` est public.
- `/actuator/health/**` est public.
- Toutes les autres routes exigent un JWT valide.
- Le JWT est vérifié avec la clé publique RSA.
- CSRF est désactivé car l'API est principalement stateless avec JWT.

## Propagation du contexte utilisateur

[AddHeadersFilter.java](/home/abaid/Neo4flix/backend/api-gateway/src/main/java/com/example/api_gateway/config/AddHeadersFilter.java)
lit le principal JWT puis ajoute des en-têtes internes :

```java
headers.set("X-User-Id", jwt.getSubject());
headers.set("X-User-Role", jwt.getClaimAsString("scope"));
```

Le flux peut être représenté ainsi :

```text
JWT
  -> sub = identifiant utilisateur
  -> scope = ROLE_ADMIN
  -> en-têtes internes
  -> filtre AuthenticationFilter
  -> UsernamePasswordAuthenticationToken
  -> autorisation @PreAuthorize
```

## CORS

Le gateway autorise les origines locales Angular :

```text
http://localhost:4200
https://localhost:4200
```

Les méthodes autorisées sont `GET`, `POST`, `PUT`, `DELETE` et `OPTIONS`.
Le frontend est donc autorisé à envoyer des cookies si nécessaire et les
en-têtes `Authorization` sont déjà autorisés dans `allowedHeaders(*)`.

## Exemple avec l'Angular interceptor

Dans [auth.interceptor.ts](/home/abaid/Neo4flix/frontend/src/app/core/interceptors/auth.interceptor.ts),
Angular ajoute automatiquement le Bearer token :

```typescript
request.clone({
  setHeaders: { Authorization: `Bearer ${session.accessToken}` }
})
```