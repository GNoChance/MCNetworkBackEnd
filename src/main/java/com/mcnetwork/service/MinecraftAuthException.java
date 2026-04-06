package com.mcnetwork.service;

/**
 * Lancée lors d'un échec dans le flux d'authentification Microsoft/Minecraft.
 * Le {@link Reason} permet au contrôleur de renvoyer un message d'erreur précis au frontend.
 */
public class MinecraftAuthException extends RuntimeException {

    public enum Reason {
        /** Le compte Microsoft ne possède pas Minecraft (404 sur /minecraft/profile). */
        NO_MINECRAFT_LICENSE,
        /** Aucun profil Xbox Live associé au compte Microsoft (XSTS XErr 2148916233). */
        NO_XBOX_ACCOUNT,
        /** Compte enfant : consentement parental requis (XSTS XErr 2148916238). */
        CHILD_ACCOUNT,
        /** Code d'autorisation invalide ou expiré (réponse 4xx de Microsoft). */
        INVALID_CODE,
        /** Erreur inattendue. */
        UNKNOWN
    }

    private final Reason reason;

    public MinecraftAuthException(String message, Reason reason) {
        super(message);
        this.reason = reason;
    }

    public MinecraftAuthException(String message, Reason reason, Throwable cause) {
        super(message, cause);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}
