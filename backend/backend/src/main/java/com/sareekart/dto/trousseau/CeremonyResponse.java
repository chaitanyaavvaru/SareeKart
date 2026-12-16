package com.sareekart.dto.trousseau;

import com.sareekart.entity.TrousseauCeremony;
import com.sareekart.entity.enums.CeremonyType;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Data
@Builder
public class CeremonyResponse {

    private Long id;
    private String name;
    private CeremonyType ceremonyType;
    private LocalDate ceremonyDate;
    private String notes;
    private List<ItemResponse> items;
    private LocalDateTime createdAt;

    public static CeremonyResponse from(TrousseauCeremony c) {
        return CeremonyResponse.builder()
                .id(c.getId())
                .name(c.getName())
                .ceremonyType(c.getCeremonyType())
                .ceremonyDate(c.getCeremonyDate())
                .notes(c.getNotes())
                .items(c.getItems().stream()
                        .map(ItemResponse::from)
                        .collect(Collectors.toList()))
                .createdAt(c.getCreatedAt())
                .build();
    }
}
