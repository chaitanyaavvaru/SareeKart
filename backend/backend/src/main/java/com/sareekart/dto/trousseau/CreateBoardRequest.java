package com.sareekart.dto.trousseau;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class CreateBoardRequest {

    @NotBlank(message = "Board title is required")
    @Size(max = 200)
    private String title;

    private LocalDate weddingDate;

    private BigDecimal budgetLimit;
}
