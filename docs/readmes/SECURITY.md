# Sécurité de Neo4flix

Ce document décrit les mesures de sécurité mises en place dans le projet et les
limites connues à connaître pour l'audit.

## Authentification et sessions

- **Mots de passe** : hachés avec BCrypt (`PasswordEncoder` dans
  `user-service`), jamais stockés ni renvoyés en clair.
- **Politique de mot de passe** : 12 caractères minimum, majuscule, minuscule,
  chiffre et caractère spécial (`PasswordPolicy`).
- **Access token** : JWT signé RSA (`RS256`), durée de vie 5 minutes, émis par
  `user-service`, vérifié par `api-gateway` avec la clé publique.
- **Refresh token** : chaîne aléatoire de 256 bits (`SecureRandom`), stockée
  **hashée en SHA-256** dans Neo4j, rotation à chaque rafraîchissement,
  révocation au logout et lors d'un changement de mot de passe ou d'email.
- **2FA (TOTP)** : activation/désactivation dans `/api/me/2fa/**`, code à 6
  chiffres demandé au login lorsque la 2FA est activée.

## Secret 2FA au repos — limite connue

Le secret TOTP (`Auth.twoFactorSecret`) est stocké dans le nœud Neo4j `User` en
Base32, **non chiffré**. Ce choix est documenté comme limite :

- l'accès à Neo4j est restreint à la machine locale (`127.0.0.1:7474` et
  `127.0.0.1:7687` dans `backend/docker-compose.yml`) et protégé par un mot de
  passe administrateur ;
- le secret n'est jamais renvoyé par l'API (`MeResponse` n'expose que
  `twoFactorEnabled`) ;
- en production, ce secret devrait être chiffré au repos (AES-GCM avec clé
  gérée hors base, par exemple via variable d'environnement ou secret Docker).

## Transport — HTTPS via Caddy

Le conteneur `frontend` sert l'application Angular via **Caddy** en HTTPS
(`frontend/Caddyfile`) et proxy les requêtes `/api/*` vers `api-gateway:8888`
sur le réseau Docker interne.

- Pour le développement et l'audit local, Caddy utilise `tls internal`, c'est à
  dire un certificat émis par l'**autorité de certification interne de Caddy**
  (auto-signée). Le trafic est bien chiffré par TLS, mais le navigateur affiche
  un avertissement tant que la CA interne n'est pas approuvée. Pour accepter le
  certificat : continuer vers la page malgré l'avertissement, ou importer la
  CA de Caddy dans le système.
- En production, remplacer `tls internal` par un certificat valide (domaine
  public avec Let's Encrypt automatique, ou certificat fourni dans Caddy).

## Ports exposés

Seuls le frontend (`4200:8080`, HTTPS via Caddy), le discovery-service
(`8761`) et les ports d'administration locaux sont publiés :

- Neo4j : `127.0.0.1:7474` et `127.0.0.1:7687` (accessibles uniquement depuis
  la machine hôte, pour la démonstration du graphe) ;
- API Gateway : `127.0.0.1:8888` (accessible uniquement depuis la machine
  hôte, pour Postman / debug en HTTP) ;
- les services métier (`user-service`, `movie-service`, `rating-service`) ne
  publient aucun port sur l'hôte : ils ne sont joignables que par le réseau
  Docker interne, via `api-gateway`.

## En-têtes internes

`api-gateway` valide le JWT puis transmet l'identité aux microservices via
`X-User-Id` et `X-User-Role`. Caddy supprime ces en-têtes entrants. Les services
métier font confiance à ces en-têtes car ils ne sont pas exposés directement.

## Recommandation (graph Cypher)

Le microservice `recommendation-service` (`/api/recommendation/**`, JWT requis)
génère des recommandations à partir du graphe Neo4j partagé
(`(:User)-[:GAVE_RATING]->(:Rating)-[:FOR_MOVIE]->(:Movie)-[:HAS_GENRE]->(:Genre)`).
Il combine **content-based filtering** (genres des films notés ≥ 4) et
**collaborative filtering** (utilisateurs aux goûts proches), avec un fallback
vers les films les mieux notés si l'utilisateur n'a encore rien noté. Toutes les
requêtes Cypher sont paramétrées (`$userId`, `$genre`, `$year`), le `userId`
venant du JWT transmis par le gateway. Détails et requêtes :
[`backend/recommendation-service/README.md`](backend/recommendation-service/README.md).

## Limites connues (non bloquantes, à mentionner à l'audit)

- Pas de limitation de tentatives (rate limiting) sur `/api/auth/login` et les
  codes 2FA.
- Pas de codes de secours (recovery codes) pour la 2FA.
- Un code TOTP reste accepté pendant la fenêtre de tolérance (±30 s).
- L'activation/désactivation de la 2FA ne révoque pas les refresh tokens déjà
  émis.
- `deleteMe` est réservé aux comptes `ROLE_USER` (un compte ADMIN ne peut pas
  supprimer son propre compte via l'API).
