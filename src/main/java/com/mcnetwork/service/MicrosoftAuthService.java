package com.mcnetwork.service;

import com.mcnetwork.model.Player;
import com.mcnetwork.repository.PlayerRepository;
import com.mcnetwork.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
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
        String encodedRedirect = URLEncoder.encode(redirectUri, StandardCharsets.UTF_8);
        return "https://login.microsoftonline.com/" + tenantId + "/oauth2/v2.0/authorize"
                + "?client_id=" + clientId
                + "&response_type=code"
                + "&redirect_uri=" + encodedRedirect
                + "&scope=XboxLive.signin%20offline_access"
                + "&response_mode=query";
    }

    // ── Étapes 2-8 : Flow complet depuis le code Microsoft ──────────────────

    public Map<String, String> authenticateWithCode(String code) {
        String msAccessToken  = getMicrosoftAccessToken(code);
        String xblToken       = getXboxLiveToken(msAccessToken);
        Map<String, String> xstsData  = getXstsToken(xblToken);
        String minecraftToken = getMinecraftToken(xstsData.get("token"), xstsData.get("uhs"));
        Map<String, String> profile   = getMinecraftProfile(minecraftToken);

        Player player = saveOrUpdatePlayer(profile);
        String jwt    = jwtService.generateToken(player.getMinecraftUuid(), player.getUsername());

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
        WebClient client = webClientBuilder
                .baseUrl("https://login.microsoftonline.com/" + tenantId)
                .build();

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
                .onStatus(
                        status -> status.is4xxClientError(),
                        res -> res.bodyToMono(String.class)
                                .map(err -> new MinecraftAuthException(
                                        "Code Microsoft invalide ou expiré : " + err,
                                        MinecraftAuthException.Reason.INVALID_CODE))
                )
                .bodyToMono(Map.class)
                .block();

        String token = response != null ? (String) response.get("access_token") : null;
        if (token == null) {
            throw new MinecraftAuthException(
                    "access_token absent dans la réponse Microsoft",
                    MinecraftAuthException.Reason.INVALID_CODE);
        }
        return token;
    }

    @SuppressWarnings("unchecked")
    private String getXboxLiveToken(String msAccessToken) {
        WebClient client = webClientBuilder
                .baseUrl("https://user.auth.xboxlive.com")
                .build();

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
                .onStatus(
                        status -> status.isError(),
                        res -> res.bodyToMono(String.class)
                                .map(err -> new MinecraftAuthException(
                                        "Échec Xbox Live : " + err,
                                        MinecraftAuthException.Reason.NO_XBOX_ACCOUNT))
                )
                .bodyToMono(Map.class)
                .block();

        String token = response != null ? (String) response.get("Token") : null;
        if (token == null) {
            throw new MinecraftAuthException(
                    "Token absent dans la réponse Xbox Live",
                    MinecraftAuthException.Reason.NO_XBOX_ACCOUNT);
        }
        return token;
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> getXstsToken(String xblToken) {
        WebClient client = webClientBuilder
                .baseUrl("https://xsts.auth.xboxlive.com")
                .build();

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
                .onStatus(
                        status -> status.isError(),
                        res -> res.bodyToMono(Map.class)
                                .flatMap(errBody -> {
                                    Number xErr = (Number) errBody.get("XErr");
                                    if (xErr != null) {
                                        long code = xErr.longValue();
                                        if (code == 2148916233L) {
                                            return Mono.error(new MinecraftAuthException(
                                                    "Aucun profil Xbox Live associé à ce compte Microsoft",
                                                    MinecraftAuthException.Reason.NO_XBOX_ACCOUNT));
                                        }
                                        if (code == 2148916238L) {
                                            return Mono.error(new MinecraftAuthException(
                                                    "Compte enfant : consentement parental requis",
                                                    MinecraftAuthException.Reason.CHILD_ACCOUNT));
                                        }
                                    }
                                    return Mono.error(new MinecraftAuthException(
                                            "Erreur XSTS inconnue : " + errBody,
                                            MinecraftAuthException.Reason.UNKNOWN));
                                })
                )
                .bodyToMono(Map.class)
                .block();

        if (response == null) {
            throw new MinecraftAuthException(
                    "Réponse XSTS vide",
                    MinecraftAuthException.Reason.UNKNOWN);
        }

        String xstsToken = (String) response.get("Token");
        Map<String, Object> displayClaims = (Map<String, Object>) response.get("DisplayClaims");
        List<Map<String, String>> xuiList  = (List<Map<String, String>>) displayClaims.get("xui");
        String uhs = xuiList.get(0).get("uhs");

        return Map.of("token", xstsToken, "uhs", uhs);
    }

    @SuppressWarnings("unchecked")
    private String getMinecraftToken(String xstsToken, String userHash) {
        WebClient client = webClientBuilder
                .baseUrl("https://api.minecraftservices.com")
                .build();

        Map<String, String> payload = Map.of(
                "identityToken", "XBL3.0 x=" + userHash + ";" + xstsToken
        );

        Map<String, Object> response = client.post()
                .uri("/authentication/login_with_xbox")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(payload)
                .retrieve()
                .onStatus(
                        status -> status.isError(),
                        res -> res.bodyToMono(String.class)
                                .map(err -> new MinecraftAuthException(
                                        "Échec login Minecraft via Xbox : " + err,
                                        MinecraftAuthException.Reason.UNKNOWN))
                )
                .bodyToMono(Map.class)
                .block();

        String token = response != null ? (String) response.get("access_token") : null;
        if (token == null) {
            throw new MinecraftAuthException(
                    "access_token absent dans la réponse Minecraft",
                    MinecraftAuthException.Reason.UNKNOWN);
        }
        return token;
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> getMinecraftProfile(String minecraftToken) {
        WebClient client = webClientBuilder
                .baseUrl("https://api.minecraftservices.com")
                .build();

        Map<String, Object> profile = client.get()
                .uri("/minecraft/profile")
                .header("Authorization", "Bearer " + minecraftToken)
                .retrieve()
                .onStatus(
                        status -> status.value() == 404,
                        res -> Mono.error(new MinecraftAuthException(
                                "Ce compte Microsoft ne possède pas Minecraft Java Edition",
                                MinecraftAuthException.Reason.NO_MINECRAFT_LICENSE))
                )
                .onStatus(
                        status -> status.isError(),
                        res -> res.bodyToMono(String.class)
                                .map(err -> new MinecraftAuthException(
                                        "Erreur lors de la récupération du profil Minecraft : " + err,
                                        MinecraftAuthException.Reason.UNKNOWN))
                )
                .bodyToMono(Map.class)
                .block();

        if (profile == null) {
            throw new MinecraftAuthException(
                    "Profil Minecraft vide",
                    MinecraftAuthException.Reason.UNKNOWN);
        }

        String uuid     = (String) profile.get("id");
        String username = (String) profile.get("name");

        if (uuid == null || uuid.isBlank()) {
            throw new MinecraftAuthException(
                    "UUID absent dans le profil Minecraft",
                    MinecraftAuthException.Reason.NO_MINECRAFT_LICENSE);
        }

        // Récupère l'URL du skin actif (type SKIN, state ACTIVE en priorité)
        String skinUrl = null;
        List<Map<String, Object>> skins = (List<Map<String, Object>>) profile.get("skins");
        if (skins != null) {
            skinUrl = skins.stream()
                    .filter(s -> "ACTIVE".equals(s.get("state")))
                    .map(s -> (String) s.get("url"))
                    .findFirst()
                    .orElseGet(() -> skins.isEmpty() ? null : (String) skins.get(0).get("url"));
        }

        log.info("Profil récupéré — UUID: {}, pseudo: {}, skin: {}", uuid, username, skinUrl);

        return Map.of(
                "uuid",     uuid,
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
        player.setSkinUrl(skinUrl.isBlank() ? null : skinUrl);
        player.setLastLogin(LocalDateTime.now());

        return playerRepository.save(player);
    }
}
