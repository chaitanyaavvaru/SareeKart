package com.sareekart.dto.trousseau;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AddCollaboratorRequest {

    @NotBlank(message = "Collaborator name is required")
    @Size(max = 150)
    private String name;

    @Size(max = 20)
    private String phone;

    @Size(max = 255)
    private String email;
}
