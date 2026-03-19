package com.mcnetwork.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "connection_history")
@Data
@NoArgsConstructor
public class ConnectionHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "server_id")
    private Server server;

    private String serverName;

    private LocalDateTime connectedAt;

    private LocalDateTime disconnectedAt;

    // Durée en minutes
    private Integer durationMinutes;

    @PrePersist
    protected void onCreate() {
        connectedAt = LocalDateTime.now();
    }
}
