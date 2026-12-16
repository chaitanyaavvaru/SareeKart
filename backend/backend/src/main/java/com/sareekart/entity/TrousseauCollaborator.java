package com.sareekart.entity;

import com.sareekart.entity.enums.CollaboratorStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString(callSuper = true)
@Entity
@Table(name = "trousseau_collaborators")
public class TrousseauCollaborator extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "board_id", nullable = false)
    @ToString.Exclude
    private TrousseauBoard board;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "email", length = 255)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CollaboratorStatus status = CollaboratorStatus.PENDING;

    @Column(name = "share_token", unique = true, length = 64)
    private String shareToken;

    @Column(name = "token_expires_at")
    private LocalDateTime tokenExpiresAt;
}
