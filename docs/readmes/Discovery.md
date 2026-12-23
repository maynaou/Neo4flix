# Eureka Discovery

Eureka permet à un microservice de trouver les autres services sans connaître
leur adresse IP interne. Les applications utilisent des noms comme
`USER-SERVICE` ou `MOVIE-SERVICE`.

```mermaid
flowchart LR
    U[User Service] -->|registre| E[Eureka Server :8761]
    M[Movie Service] -->|registre| E
    R[Rating Service] -->|registre| E
    G[API Gateway] -->|résout lb://USER-SERVICE| E
    G -->|route la requête| U
```

## Le discovery dans le projet

Le serveur Eureka est démarré depuis
[discovery-service](/home/abaid/Neo4flix/backend/discovery-service).
Sa configuration désactive l'enregistrement du serveur sur lui-même :

```properties
spring.application.name=discovery-service
server.port=8761
eureka.client.fetch-registry=false
eureka.client.register-with-eureka=false
```

Les autres services sont configurés pour rejoindre Eureka :

```properties
spring.cloud.discovery.enabled=true
eureka.client.service-url.defaultZone=http://discovery-service:8761/eureka
```

Cette adresse fonctionne avec Docker Compose grâce au nom DNS
`discovery-service`, fourni par Docker.

## Exemple de résolution

Dans [application.yml](/home/abaid/Neo4flix/backend/api-gateway/src/main/resources/application.yml),
le gateway utilise :

```yaml
uri: lb://USER-SERVICE
```

`lb://` demande au Spring Cloud LoadBalancer de consulter Eureka et de choisir
une instance enregistrée sous le nom `USER-SERVICE`.

## Vérifier Eureka

Avec la stack Docker démarrée :

```bash
curl http://localhost:8761/actuator/health
```

L'interface Eureka est disponible sur `http://localhost:8761`.
Les services apparaissent selon leur `spring.application.name`.

## Limites et bonnes pratiques

- Eureka fonctionne pour la résolution interne, pas pour exposer les services au navigateur.
- Chaque service conserve ses routes REST malgré son adresse réseau abstraite.
- En production, une supervision externe serait nécessaire pour surveiller les
  instances absentes ou dégradées.