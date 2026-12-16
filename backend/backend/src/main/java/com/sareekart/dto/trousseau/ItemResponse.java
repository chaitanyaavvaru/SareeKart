package com.sareekart.dto.trousseau;

import com.sareekart.entity.TrousseauItem;
import com.sareekart.entity.TrousseauVote;
import com.sareekart.entity.enums.VoteReaction;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.stream.Collectors;

@Data
@Builder
public class ItemResponse {

    private Long id;
    private Long ceremonyId;
    private Long productId;
    private String productName;
    private String productSlug;
    private BigDecimal price;
    private String primaryImageUrl;
    private Integer quantity;
    private String notes;
    private Map<String, Long> voteCounts; // LOVE/LIKE/SKIP → count
    private LocalDateTime createdAt;

    public static ItemResponse from(TrousseauItem item) {
        Map<String, Long> counts = item.getVotes().stream()
                .collect(Collectors.groupingBy(
                        v -> v.getReaction().name(),
                        Collectors.counting()));
        for (VoteReaction r : VoteReaction.values()) {
            counts.putIfAbsent(r.name(), 0L);
        }

        String imageUrl = null;
        if (item.getProduct().getPrimaryImage() != null) {
            imageUrl = item.getProduct().getPrimaryImage().getUrl();
        }

        return ItemResponse.builder()
                .id(item.getId())
                .ceremonyId(item.getCeremony().getId())
                .productId(item.getProduct().getId())
                .productName(item.getProduct().getName())
                .productSlug(item.getProduct().getSlug())
                .price(item.getProduct().getEffectivePrice())
                .primaryImageUrl(imageUrl)
                .quantity(item.getQuantity())
                .notes(item.getNotes())
                .voteCounts(counts)
                .createdAt(item.getCreatedAt())
                .build();
    }
}
