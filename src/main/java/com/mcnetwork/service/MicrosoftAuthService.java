package com.mcnetwork.service;

import com.mcnetwork.model.Player;
import com.mcnetwork.repository.PlayerRepository;
import com.mcnetwork.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.http.MediaType;

import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class MicrosoftAuthService {

    private final PlayerRepository playerRepository;
    private final JwtService jwtService;
    private final WebClient.Builder webClientBuilder;

    @Value("${microsoft.client-id}")
    private String clientId;

    @Value("${microsoft.client-secret}")
    private String clientSecret;

    @Value("${microsoft.redirect-uri}")
    private String redirectUri;

    @Value("${microsoft.tenant-id}")
    private String tenantId;

    // ── Étape 1 : URL de redirection vers Microsoft ──────────────────────────
    public String buildMicrosoftAuthUrl() {
        return "https://login.microsoftonline.com/" + tenantId + "/oauth2/v2.0/authorize"
                + "?client_id=" + clientId
                + "&response_type=code"
                + "&redirect_uri=" + redirectUri
                + "&scope=XboxLive.signin%20offline_access"
                + "&response_mode=query";
    }

    // ── Étape 2-6 : Flow complet depuis le code Microsoft ────────────────────
    public Map<String, String> authenticateWithCode(String code) {
        // 2. Code → MS Access Token
        String msAccessToken = getMicrosoftAccessToken(code);

        // 3. MS Access Token → Xbox Live Token
        String xblToken = getXboxLiveToken(msAccessToken);

        // 4. XBL Token → XSTS Token
        Map<String, String> xstsData = getXstsToken(xblToken);
        String xstsToken = xstsData.get("token");
        String userHash    = xstsData.get("uhs");

        // 5. XSTS → Minecraft Access Token
        String minecraftToken = getMinecraftToken(xstsToken, userHash);

        // 6. Minecraft Token → Profil joueur (UUID + pseudo + skin)
        Map<String, String> profile = getMinecraftProfile(minecraftToken);

        // 7. Sauvegarde ou màj du joueur en BDD
        Player player = saveOrUpdatePlayer(profile);

        // 8. Génère le JWT interne
        String jwt = jwtService.generateToken(player.getMinecraftUuid(), player.getUsername());

        return Map.of(
            "token",    jwt,
            "username", player.getUsername(),
            "uuid",     player.getMinecraftUuid(),
            "skinUrl",  player.getSkinUrl() != null ? player.getSkinUrl() : ""
        );
    }

    // ── Appels API privés ────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private String getMicrosoftAccessToken(String code) {
        WebClient client = webClientBuilder.baseUrl(
            "https://login.microsoftonline.com/" + tenantId
        ).build();

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("client_id",     clientId);
        body.add("client_secret", clientSecret);
        body.add("code",          code);
        body.add("redirect_uri",  redirectUri);
        body.add("grant_type",    "authorization_code");

        Map<String, Object> response = client.post()
            .uri("/oauth2/v2.0/token")
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .bodyValue(body)
            .retrieve()
            .bodyToMono(Map.class)
            .block();

        return (String) response.get("access_token");
    }

    @SuppressWarnings("unchecked")
    private String getXboxLiveToken(String msAccessToken) {
        WebClient client = webClientBuilder
            .baseUrl("https://user.auth.xboxlive.com").build();

        Map<String, Object> payload = Map.of(
            "Properties", Map.of(
                "AuthMethod", "RPS",
                "SiteName",   "user.auth.xboxlive.com",
                "RpsTicket",  "d=" + msAccessToken
            ),
            "RelyingParty", "http://auth.xboxlive.com",
            "TokenType",    "JWT"
        );

        Map<String, Object> response = client.post()
            .uri("/user/authenticate")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(payload)
            .retrieve()
            .bodyToMono(Map.class)
            .block();

        return (String) response.get("Token");
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> getXstsToken(String xblToken) {
        WebClient client = webClientBuilder
            .baseUrl("https://xsts.auth.xboxlive.com").build();

        Map<String, Object> payload = Map.of(
            "Properties", Map.of(
                "SandboxId",  "RETAIL",
                "UserTokens", new String[]{ xblToken }
            ),
            "RelyingParty", "rp://api.minecraftservices.com/",
            "TokenType",    "JWT"
        );

        Map<String, Object> response = client.post()
            .uri("/xsts/authorize")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(payload)
            .retrieve()
            .bodyToMono(Map.class)
            .block();

        String xstsToken = (String) response.get("Token");
        Map<String, Object> displayClaims = (Map<String, Object>) response.get("DisplayClaims");
        var xuiList = (java.util.List<Map<String, String>>) displayClaims.get("xui");
        String uhs = xuiList.get(0).get("uhs");

        return Map.of("token", xstsToken, "uhs", uhs);
    }

    @SuppressWarnings("unchecked")
    private String getMinecraftToken(String xstsToken, String userHash) {
        WebClient client = webClientBuilder
            .baseUrl("https://api.minecraftservices.com").build();

        Map<String, String> payload = Map.of(
            "identityToken", "XBL3.0 x=" + userHash + ";" + xstsToken
        );

        Map<String, Object> response = client.post()
            .uri("/authentication/login_with_xbox")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(payload)
            .retrieve()
            .bodyToMono(Map.class)
            .block();

        return (String) response.get("access_token");
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> getMinecraftProfile(String minecraftToken) {
        WebClient client = webClientBuilder
            .baseUrl("https://api.minecraftservices.com").build();

        Map<String, Object> profile = client.get()
            .uri("/minecraft/profile")
            .header("Authorization", "Bearer " + minecraftToken)
            .retrieve()
            .bodyToMono(Map.class)
            .block();

        String uuid     = (String) profile.get("id");
        String username = (String) profile.get("name");

        // Récupère l'URL du skin
        String skinUrl = null;
        var skins = (java.util.List<Map<String, Object>>) profile.get("skins");
        if (skins != null && !skins.isEmpty()) {
            skinUrl = (String) skins.get(0).get("url");
        }

        return Map.of(
            "uuid",     uuid     != null ? uuid     : "",
            "username", username != null ? username : "",
            "skinUrl",  skinUrl  != null ? skinUrl  : ""
        );
    }

    private Player saveOrUpdatePlayer(Map<String, String> profile) {
        String uuid     = profile.get("uuid");
        String username = profile.get("username");
        String skinUrl  = profile.get("skinUrl");

        Player player = playerRepository.findByMinecraftUuid(uuid)
            .orElse(new Player());

        player.setMinecraftUuid(uuid);
        player.setUsername(username);
        player.setSkinUrl(skinUrl);
        player.setLastLogin(LocalDateTime.now());

        return playerRepository.save(player);
    }
}
