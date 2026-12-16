package com.sareekart.entity;

import com.sareekart.entity.enums.VoteReaction;
import jakarta.persistence.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString(callSuper = true)
@Entity
@Table(name = "trousseau_votes",
       uniqueConstraints = @UniqueConstraint(name = "uq_tv", columnNames = {"item_id", "collaborator_id"}))
public class TrousseauVote extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "item_id", nullable = false)
    @ToString.Exclude
    private TrousseauItem item;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "collaborator_id", nullable = false)
    @ToString.Exclude
    private TrousseauCollaborator collaborator;

    @Enumerated(EnumType.STRING)
    @Column(name = "reaction", nullable = false, length = 10)
    private VoteReaction reaction;

    @Column(name = "note", columnDefinition = "TEXT")
    private String note;
}
