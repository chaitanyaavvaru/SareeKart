package com.sareekart.entity;

import com.sareekart.entity.enums.CeremonyType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString(callSuper = true)
@Entity
@Table(name = "trousseau_ceremonies")
public class TrousseauCeremony extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "board_id", nullable = false)
    @ToString.Exclude
    private TrousseauBoard board;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "ceremony_type", nullable = false, length = 20)
    private CeremonyType ceremonyType = CeremonyType.OTHER;

    @Column(name = "ceremony_date")
    private LocalDate ceremonyDate;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @OneToMany(mappedBy = "ceremony", cascade = CascadeType.ALL, orphanRemoval = true)
    @ToString.Exclude
    private List<TrousseauItem> items = new ArrayList<>();
}
