package com.mcnetwork.dto;

import lombok.Data;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class HistoryDTO {
    private Long id;
    private String serverName;
    private LocalDateTime connectedAt;
    private Integer durationMinutes;
}
