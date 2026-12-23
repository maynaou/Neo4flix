# Caddy et HTTPS

Dans Neo4flix, Caddy sert le build Angular produit dans `frontend/dist` puis
redirige les requêtes API vers le gateway.

```mermaid
flowchart LR
    B[Navigateur HTTPS] -->|Static files| C[Caddy :8080]
    C -->|try_files / index.html| A[Angular SPA]
    B -->|/api/*| C
    C -->|reverse_proxy| G[API Gateway :8888]
    G -->|lb://| S[Spring services]
```

## Fichier Docker

[Dockerfile](/home/abaid/Neo4flix/frontend/Dockerfile)
effectue deux étapes :

1. construit Angular avec Node
2. copie le build dans une image Caddy Alpine

```dockerfile
FROM node:24-alpine AS build
RUN npm ci
RUN npm run build

FROM caddy:2-alpine
COPY Caddyfile /etc/caddy/Caddyfile
COPY --from=build /app/dist/*/browser /usr/share/caddy
```

## Configuration Caddy

[Caddyfile](/home/abaid/Neo4flix/frontend/Caddyfile) configure :

```text
https://localhost:8080
```

Caddy utilise `tls internal`, donc le certificat est adapté au développement
local. Ce n'est pas un certificat public pour Internet.

## Fonctionnalités principales

### Servir les fichiers statiques

```text
root * /usr/share/caddy
file_server
```

### Activer la compression

```text
encode zstd gzip
```

### Protéger la taille des requêtes

```text
request_body {
    max_size 12MB
}
```

### Router les API

```text
handle /api/* {
    reverse_proxy api-gateway:8888
}
```

Caddy utilise `api-gateway` comme nom DNS Docker. Le navigateur ne doit donc pas
connaître les conteneurs internes ni les ports Spring individuels.

### SPA fallback

```text
handle {
    try_files {path} /index.html
    file_server
}
```

Si l'utilisateur ouvre directement `/films/interstellar`, Caddy cherche d'abord
la route statique. Sinon, il renvoie `index.html`; Angular lit ensuite l'URL
avec son routeur.

## Pourquoi Caddy remplace Nginx

La documentation historique mentionne parfois `nginx.conf.template`, mais le
Dockerfile actuel utilise bien Caddy. Caddy fournit HTTPS automatique ou local
et une configuration lisible pour le proxy inverse.