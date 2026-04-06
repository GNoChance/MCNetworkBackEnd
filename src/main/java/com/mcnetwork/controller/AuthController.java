package com.mcnetwork.controller;

import com.mcnetwork.service.MicrosoftAuthService;
import com.mcnetwork.service.MinecraftAuthException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.view.RedirectView;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final MicrosoftAuthService microsoftAuthService;

    @Value("${frontend.url}")
    private String frontendUrl;

    /** Redirige le navigateur vers la page de connexion Microsoft. */
    @GetMapping("/microsoft")
    public RedirectView redirectToMicrosoft() {
        return new RedirectView(microsoftAuthService.buildMicrosoftAuthUrl());
    }

    /**
     * Callback OAuth2 : Microsoft rappelle ici avec le code d'autorisation.
     * En cas de succès, redirige vers le frontend avec le JWT en paramètre.
     * En cas d'échec, redirige avec un code d'erreur descriptif.
     */
    @GetMapping("/callback")
    public RedirectView handleCallback(@RequestParam(required = false) String code,
                                       @RequestParam(required = false) String error) {
        if (error != null) {
            log.warn("Microsoft a retourné une erreur OAuth : {}", error);
            return redirectError("oauth_denied");
        }
        if (code == null) {
            return redirectError("missing_code");
        }

        try {
            log.info("Début du flux d'authentification Microsoft...");
            Map<String, String> result = microsoftAuthService.authenticateWithCode(code);
            log.info("Authentification réussie pour : {}", result.get("username"));

            String redirectUrl = frontendUrl + "/callback"
                    + "?token="    + result.get("token")
                    + "&username=" + result.get("username")
                    + "&uuid="     + result.get("uuid");

            return new RedirectView(redirectUrl);

        } catch (MinecraftAuthException e) {
            String errorCode = switch (e.getReason()) {
                case NO_MINECRAFT_LICENSE -> "no_minecraft";
                case NO_XBOX_ACCOUNT      -> "no_xbox";
                case CHILD_ACCOUNT        -> "child_account";
                case INVALID_CODE         -> "invalid_code";
                default                   -> "auth_failed";
            };
            log.warn("Échec authentification [{}] : {}", errorCode, e.getMessage());
            return redirectError(errorCode);

        } catch (Exception e) {
            log.error("Erreur inattendue lors de l'authentification : {}", e.getMessage(), e);
            return redirectError("auth_failed");
        }
    }

    private RedirectView redirectError(String code) {
        return new RedirectView(frontendUrl + "/login?error=" + code);
    }
}
