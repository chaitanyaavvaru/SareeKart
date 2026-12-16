package com.sareekart.dto.trousseau;

import com.sareekart.entity.enums.VoteReaction;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CastVoteRequest {

    @NotNull(message = "reaction is required (LOVE, LIKE, or SKIP)")
    private VoteReaction reaction;

    private String note;
}
