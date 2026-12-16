package com.sareekart.dto.trousseau;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
@Builder
public class VoteResponse {
    private Long itemId;
    private Map<String, Long> voteCounts;
}
