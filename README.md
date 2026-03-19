# MCNetwork — Backend

Stack : Java 21 · Spring Boot 3.2 · MySQL · JWT

## Prérequis

- Java 21+
- Maven
- MySQL en local

## Configuration

Edite `src/main/resources/application.properties` et remplace les `CHANGE_ME` :

| Clé | Description |
|-----|-------------|
| `spring.datasource.password` | Ton mot de passe MySQL |
| `jwt.secret` | Clé secrète JWT (min 32 chars) |
| `microsoft.client-id` | App ID depuis Azure Portal |
| `microsoft.client-secret` | Secret depuis Azure Portal |

## Créer l'app Microsoft Azure

1. Va sur https://portal.azure.com
2. App registrations → New registration
3. Name : MCNetwork
4. Supported account types : Personal Microsoft accounts only
5. Redirect URI : `http://localhost:8080/api/auth/callback`
6. Copie le **Application (client) ID** → `microsoft.client-id`
7. Certificates & secrets → New client secret → copie la valeur → `microsoft.client-secret`

## Lancer

```bash
./mvnw spring-boot:run
```

API disponible sur `http://localhost:8080`

## Endpoints

| Méthode | Route | Auth | Description |
|---------|-------|------|-------------|
| GET | `/api/auth/microsoft` | Non | Redirige vers Microsoft OAuth2 |
| GET | `/api/auth/callback` | Non | Callback Microsoft |
| GET | `/api/player/me` | JWT | Profil du joueur connecté |
| GET | `/api/servers` | JWT | Liste des serveurs |
| GET | `/api/history` | JWT | Historique de connexions |

## Structure

```
src/main/java/com/mcnetwork/
├── config/
│   ├── DataInitializer.java   # Seed 12 serveurs au démarrage
│   ├── SecurityConfig.java    # Config Spring Security + CORS
│   └── WebClientConfig.java   # Bean WebClient
├── controller/
│   ├── AuthController.java    # OAuth2 Microsoft
│   ├── PlayerController.java
│   ├── ServerController.java
│   └── HistoryController.java
├── dto/                       # Objets de transfert API
├── model/                     # Entités JPA
├── repository/                # Interfaces Spring Data
├── security/
│   ├── JwtService.java        # Génération/validation JWT
│   └── JwtAuthFilter.java     # Filtre HTTP
└── service/
    └── MicrosoftAuthService.java  # Flow OAuth2 complet
```
