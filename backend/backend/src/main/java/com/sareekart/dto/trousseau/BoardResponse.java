package com.sareekart.dto.trousseau;

import com.sareekart.entity.TrousseauBoard;
import com.sareekart.entity.enums.BoardStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Data
@Builder
public class BoardResponse {

    private Long id;
    private String title;
    private LocalDate weddingDate;
    private BigDecimal budgetLimit;
    private BoardStatus status;
    private String ownerName;
    private List<CeremonyResponse> ceremonies;
    private List<CollaboratorResponse> collaborators;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static BoardResponse from(TrousseauBoard board) {
        return BoardResponse.builder()
                .id(board.getId())
                .title(board.getTitle())
                .weddingDate(board.getWeddingDate())
                .budgetLimit(board.getBudgetLimit())
                .status(board.getStatus())
                .ownerName(board.getOwner().getFullName())
                .ceremonies(board.getCeremonies().stream()
                        .map(CeremonyResponse::from)
                        .collect(Collectors.toList()))
                .collaborators(board.getCollaborators().stream()
                        .map(CollaboratorResponse::from)
                        .collect(Collectors.toList()))
                .createdAt(board.getCreatedAt())
                .updatedAt(board.getUpdatedAt())
                .build();
    }
}
