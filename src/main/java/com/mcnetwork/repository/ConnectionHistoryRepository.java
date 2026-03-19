package com.mcnetwork.repository;

import com.mcnetwork.model.ConnectionHistory;
import com.mcnetwork.model.Player;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConnectionHistoryRepository extends JpaRepository<ConnectionHistory, Long> {
    List<ConnectionHistory> findByPlayerOrderByConnectedAtDesc(Player player);
    List<ConnectionHistory> findTop10ByPlayerOrderByConnectedAtDesc(Player player);
}
