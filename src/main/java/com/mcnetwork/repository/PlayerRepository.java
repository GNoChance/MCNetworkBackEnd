package com.mcnetwork.repository;

import com.mcnetwork.model.Player;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PlayerRepository extends JpaRepository<Player, Long> {
    Optional<Player> findByMinecraftUuid(String minecraftUuid);
    Optional<Player> findByUsername(String username);
    Optional<Player> findByMicrosoftId(String microsoftId);
}
