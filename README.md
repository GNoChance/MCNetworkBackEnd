# MCNetwork — Backend

Stack : Java 21 · Spring Boot 3.2 · MySQL · JWT · Microsoft OAuth2

## Prérequis

- Java 21+
- Maven
- MySQL en local

## Configuration

Crée `src/main/resources/application.properties` (non versionné) avec les valeurs suivantes :

```properties
# Serveur
server.port=8080

# MySQL
spring.datasource.url=jdbc:mysql://localhost:3306/mcnetwork?createDatabaseIfNotExist=true&useSSL=false&serverTimezone=UTC
spring.datasource.username=root
spring.datasource.password=TON_MOT_DE_PASSE

# JPA
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=false
spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MySQL8Dialect

# JWT
jwt.secret=UNE_CLE_HEX_128_CHARS   # générer : openssl rand -hex 64
jwt.expiration=86400000

# Microsoft OAuth2
microsoft.client-id=TON_CLIENT_ID
microsoft.client-secret=TON_CLIENT_SECRET
microsoft.redirect-uri=http://localhost:8080/api/auth/callback
microsoft.tenant-id=consumers

# Frontend
frontend.url=http://localhost:5173
cors.allowed-origins=http://localhost:5173
```

## Créer l'app Azure

1. [portal.azure.com](https://portal.azure.com) → **App registrations** → New registration
2. Supported account types : **Personal Microsoft accounts only**
3. Redirect URI (type Web) : `http://localhost:8080/api/auth/callback`
4. **Overview** → copie l'*Application (client) ID* → `microsoft.client-id`
5. **Certificates & secrets** → New client secret → copie la valeur → `microsoft.client-secret`

## Lancer

```bash
./mvnw spring-boot:run
```

API disponible sur `http://localhost:8080`

## Flux d'authentification

```
GET /api/auth/microsoft
    → redirection Microsoft login
    → Xbox Live → XSTS → Minecraft token
    → GET /minecraft/profile  (UUID + skin)
    → JWT interne généré
GET /api/auth/callback?token=...&username=...&uuid=...
```

Les erreurs retournées au frontend via `?error=` :

| Code | Cause |
|---|---|
| `no_minecraft` | Le compte ne possède pas Minecraft Java |
| `no_xbox` | Aucun profil Xbox Live associé |
| `child_account` | Consentement parental requis |
| `invalid_code` | Code OAuth expiré ou invalide |
| `oauth_denied` | Connexion refusée par l'utilisateur |

## Endpoints

| Méthode | Route | Auth | Description |
|---|---|---|---|
| GET | `/api/auth/microsoft` | Non | Redirige vers Microsoft OAuth2 |
| GET | `/api/auth/callback` | Non | Callback Microsoft |
| GET | `/api/player/me` | JWT | Profil du joueur connecté |
| GET | `/api/servers` | JWT | Liste des serveurs |
| GET | `/api/history` | JWT | Historique de connexions |

## Structure

```
src/main/java/com/mcnetwork/
├── config/
│   ├── DataInitializer.java       # Seed serveurs au démarrage
│   ├── SecurityConfig.java        # Spring Security + CORS
│   └── WebClientConfig.java       # Bean WebClient
├── controller/
│   ├── AuthController.java        # OAuth2 Microsoft
│   ├── PlayerController.java
│   ├── ServerController.java
│   └── HistoryController.java
├── dto/
├── model/
├── repository/
├── security/
│   ├── JwtService.java            # Génération / validation JWT
│   └── JwtAuthFilter.java         # Filtre HTTP
└── service/
    ├── MicrosoftAuthService.java  # Flow OAuth2 complet
    └── MinecraftAuthException.java
```
