package com.sareekart.dto.trousseau;

import com.sareekart.entity.TrousseauCollaborator;
import com.sareekart.entity.enums.CollaboratorStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class CollaboratorResponse {

    private Long id;
    private String name;
    private String phone;
    private String email;
    private CollaboratorStatus status;
    private String shareToken;
    private LocalDateTime tokenExpiresAt;
    private LocalDateTime createdAt;

    public static CollaboratorResponse from(TrousseauCollaborator c) {
        return CollaboratorResponse.builder()
                .id(c.getId())
                .name(c.getName())
                .phone(c.getPhone())
                .email(c.getEmail())
                .status(c.getStatus())
                .shareToken(c.getShareToken())
                .tokenExpiresAt(c.getTokenExpiresAt())
                .createdAt(c.getCreatedAt())
                .build();
    }
}
