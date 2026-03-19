package com.mcnetwork.controller;

import com.mcnetwork.service.MicrosoftAuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.view.RedirectView;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final MicrosoftAuthService microsoftAuthService;

    @Value("${frontend.url}")
    private String frontendUrl;

    // Étape 1 : Redirige vers Microsoft
    @GetMapping("/microsoft")
    public RedirectView redirectToMicrosoft() {
        String url = microsoftAuthService.buildMicrosoftAuthUrl();
        return new RedirectView(url);
    }

    // Étape 2 : Microsoft rappelle ici avec le code
    @GetMapping("/callback")
    public RedirectView handleCallback(@RequestParam String code,
                                       @RequestParam(required = false) String error) {
        if (error != null) {
            return new RedirectView(frontendUrl + "/login?error=" + error);
        }

        try {
            Map<String, String> result = microsoftAuthService.authenticateWithCode(code);

            // Redirige vers le frontend avec le token en param
            String redirectUrl = frontendUrl + "/callback"
                + "?token=" + result.get("token")
                + "&username=" + result.get("username")
                + "&uuid=" + result.get("uuid");

            return new RedirectView(redirectUrl);
        } catch (Exception e) {
            return new RedirectView(frontendUrl + "/login?error=auth_failed");
        }
    }
}
