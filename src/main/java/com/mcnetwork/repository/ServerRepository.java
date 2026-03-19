package com.mcnetwork.repository;

import com.mcnetwork.model.Server;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ServerRepository extends JpaRepository<Server, Long> {
    List<Server> findByOnlineTrue();
}
