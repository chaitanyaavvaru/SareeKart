package com.sareekart.dto.trousseau;

import com.sareekart.entity.enums.CeremonyType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Data
public class CreateCeremonyRequest {

    @NotBlank(message = "Ceremony name is required")
    @Size(max = 100)
    private String name;

    private CeremonyType ceremonyType = CeremonyType.OTHER;

    private LocalDate ceremonyDate;

    private String notes;
}
