package com.sareekart.service;

import com.sareekart.dto.cart.CartItemRequest;
import com.sareekart.dto.trousseau.*;
import com.sareekart.entity.*;
import com.sareekart.entity.enums.BoardStatus;
import com.sareekart.entity.enums.CollaboratorStatus;
import com.sareekart.entity.enums.VoteReaction;
import com.sareekart.exception.BadRequestException;
import com.sareekart.exception.ResourceNotFoundException;
import com.sareekart.repository.*;
import com.sareekart.util.NullSafety;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Core service for the Trousseau Board & Ceremony Lifecycle.
 *
 * Critical invariants:
 *  - Every product must resolve against the authoritative MySQL Product record.
 *  - Never persist synthetic or mock product IDs.
 *  - Out-of-stock / inactive products cannot be added as valid items.
 *  - Board ownership is verified on every write operation.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TrousseauService {

    private static final int TOKEN_EXPIRY_DAYS = 7;

    private final TrousseauBoardRepository boardRepo;
    private final TrousseauCeremonyRepository ceremonyRepo;
    private final TrousseauItemRepository itemRepo;
    private final TrousseauCollaboratorRepository collaboratorRepo;
    private final TrousseauVoteRepository voteRepo;
    private final UserRepository userRepo;
    private final ProductRepository productRepo;
    private final CartService cartService;
    private final TrousseauSseService sseService;

    // ─────────────────────────── Board Lifecycle ────────────────────────────

    @Transactional
    public BoardResponse createBoard(Long userId, CreateBoardRequest req) {
        User owner = resolveUser(userId);
        if (boardRepo.existsByOwner_IdAndStatus(userId, BoardStatus.ACTIVE)) {
            throw new BadRequestException("You already have an active trousseau board. Archive it before creating a new one.");
        }
        TrousseauBoard board = new TrousseauBoard();
        board.setOwner(owner);
        board.setTitle(req.getTitle());
        board.setWeddingDate(req.getWeddingDate());
        board.setBudgetLimit(req.getBudgetLimit());
        board.setStatus(BoardStatus.ACTIVE);
        return BoardResponse.from(boardRepo.save(NullSafety.requirePresent(board, "Board must not be null")));
    }

    @Transactional(readOnly = true)
    public BoardResponse getMyBoard(Long userId) {
        List<TrousseauBoard> boards = boardRepo.findAllByOwner_IdAndStatus(userId, BoardStatus.ACTIVE);
        if (boards.isEmpty()) {
            throw new ResourceNotFoundException("No active trousseau board found.");
        }
        return BoardResponse.from(boards.get(0));
    }

    @Transactional
    public BoardResponse updateBoard(Long userId, Long boardId, UpdateBoardRequest req) {
        TrousseauBoard board = resolveOwnedBoard(boardId, userId);
        if (req.getTitle() != null) board.setTitle(req.getTitle());
        if (req.getWeddingDate() != null) board.setWeddingDate(req.getWeddingDate());
        if (req.getBudgetLimit() != null) board.setBudgetLimit(req.getBudgetLimit());
        return BoardResponse.from(boardRepo.save(NullSafety.requirePresent(board, "Board must not be null")));
    }

    @Transactional
    public void archiveBoard(Long userId, Long boardId) {
        TrousseauBoard board = resolveOwnedBoard(boardId, userId);
        board.setStatus(BoardStatus.ARCHIVED);
        boardRepo.save(board);
    }

    // ──────────────────────────── Ceremonies ────────────────────────────────

    @Transactional
    public CeremonyResponse addCeremony(Long userId, Long boardId, CreateCeremonyRequest req) {
        TrousseauBoard board = resolveOwnedBoard(boardId, userId);
        TrousseauCeremony ceremony = new TrousseauCeremony();
        ceremony.setBoard(board);
        ceremony.setName(req.getName());
        ceremony.setCeremonyType(req.getCeremonyType() != null ? req.getCeremonyType() : com.sareekart.entity.enums.CeremonyType.OTHER);
        ceremony.setCeremonyDate(req.getCeremonyDate());
        ceremony.setNotes(req.getNotes());
        TrousseauCeremony saved = ceremonyRepo.save(ceremony);
        sseService.publish(boardId, "CEREMONY_ADDED", CeremonyResponse.from(saved));
        return CeremonyResponse.from(saved);
    }

    @Transactional
    public void removeCeremony(Long userId, Long boardId, Long ceremonyId) {
        resolveOwnedBoard(boardId, userId);
        TrousseauCeremony ceremony = ceremonyRepo.findByIdAndBoard_Id(ceremonyId, boardId)
                .orElseThrow(() -> new ResourceNotFoundException("Ceremony", "id", ceremonyId));
        ceremonyRepo.delete(NullSafety.requirePresent(ceremony, "Ceremony must not be null"));
        sseService.publish(boardId, "CEREMONY_REMOVED", Map.of("ceremonyId", ceremonyId));
    }

    // ────────────────────────────── Items ───────────────────────────────────

    @Transactional
    public ItemResponse addItem(Long userId, Long boardId, Long ceremonyId, AddItemRequest req) {
        resolveOwnedBoard(boardId, userId);
        TrousseauCeremony ceremony = ceremonyRepo.findByIdAndBoard_Id(ceremonyId, boardId)
                .orElseThrow(() -> new ResourceNotFoundException("Ceremony", "id", ceremonyId));

        // Ground every item in the authoritative Product record
        Long productId = NullSafety.requireNonNull(req.getProductId(), "productId");
        Product product = productRepo.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));
        if (!product.getActive()) {
            throw new BadRequestException("Product '" + product.getName() + "' is not available.");
        }
        if (product.getTotalStock() <= 0) {
            throw new BadRequestException("Product '" + product.getName() + "' is out of stock.");
        }
        if (itemRepo.existsByCeremony_IdAndProduct_Id(ceremonyId, product.getId())) {
            throw new BadRequestException("Product '" + product.getName() + "' is already on this ceremony.");
        }

        TrousseauItem item = new TrousseauItem();
        item.setCeremony(ceremony);
        item.setProduct(product);
        item.setQuantity(req.getQuantity() != null ? req.getQuantity() : 1);
        item.setNotes(req.getNotes());
        TrousseauItem saved = itemRepo.save(item);

        ItemResponse response = ItemResponse.from(saved);
        sseService.publish(boardId, "ITEM_ADDED", response);
        return response;
    }

    @Transactional
    public void removeItem(Long userId, Long boardId, Long ceremonyId, Long itemId) {
        resolveOwnedBoard(boardId, userId);
        TrousseauItem item = itemRepo.findByIdAndCeremony_Id(itemId, ceremonyId)
                .orElseThrow(() -> new ResourceNotFoundException("TrousseauItem", "id", itemId));
        itemRepo.delete(NullSafety.requirePresent(item, "TrousseauItem must not be null"));
        sseService.publish(boardId, "ITEM_REMOVED", Map.of("ceremonyId", ceremonyId, "itemId", itemId));
    }

    // ──────────────────────────── Collaborators ──────────────────────────────

    @Transactional
    public CollaboratorResponse addCollaborator(Long userId, Long boardId, AddCollaboratorRequest req) {
        TrousseauBoard board = resolveOwnedBoard(boardId, userId);
        String token = generateSecureToken();
        TrousseauCollaborator col = new TrousseauCollaborator();
        col.setBoard(board);
        col.setName(req.getName());
        col.setPhone(req.getPhone());
        col.setEmail(req.getEmail());
        col.setStatus(CollaboratorStatus.PENDING);
        col.setShareToken(token);
        col.setTokenExpiresAt(LocalDateTime.now().plusDays(TOKEN_EXPIRY_DAYS));
        return CollaboratorResponse.from(collaboratorRepo.save(col));
    }

    @Transactional
    public void revokeCollaborator(Long userId, Long boardId, Long collaboratorId) {
        resolveOwnedBoard(boardId, userId);
        TrousseauCollaborator col = collaboratorRepo.findByIdAndBoard_Id(collaboratorId, boardId)
                .orElseThrow(() -> new ResourceNotFoundException("Collaborator", "id", collaboratorId));
        col.setStatus(CollaboratorStatus.REVOKED);
        col.setShareToken(null);
        col.setTokenExpiresAt(null);
        collaboratorRepo.save(col);
    }

    // ──────────────────────── Public Token-Gated View ────────────────────────

    @Transactional(readOnly = true)
    public BoardResponse getSharedView(String token) {
        TrousseauCollaborator col = collaboratorRepo
                .findByShareTokenAndTokenExpiresAtAfter(token, LocalDateTime.now())
                .orElseThrow(() -> new BadRequestException("Invalid or expired share link."));
        if (col.getStatus() == CollaboratorStatus.REVOKED) {
            throw new BadRequestException("This share link has been revoked.");
        }
        return BoardResponse.from(col.getBoard());
    }

    // ──────────────────────────── Voting ─────────────────────────────────────

    @Transactional
    public VoteResponse castVote(String token, Long itemId, CastVoteRequest req) {
        TrousseauCollaborator col = collaboratorRepo
                .findByShareTokenAndTokenExpiresAtAfter(token, LocalDateTime.now())
                .orElseThrow(() -> new BadRequestException("Invalid or expired share link."));
        if (col.getStatus() == CollaboratorStatus.REVOKED) {
            throw new BadRequestException("This share link has been revoked.");
        }
        // Activate collaborator on first vote
        if (col.getStatus() == CollaboratorStatus.PENDING) {
            col.setStatus(CollaboratorStatus.ACTIVE);
            collaboratorRepo.save(col);
        }

        Long nonNullItemId = NullSafety.requireNonNull(itemId, "itemId");
        TrousseauItem item = itemRepo.findById(nonNullItemId)
                .orElseThrow(() -> new ResourceNotFoundException("TrousseauItem", "id", nonNullItemId));

        // Upsert vote
        TrousseauVote vote = voteRepo.findByItem_IdAndCollaborator_Id(itemId, col.getId())
                .orElse(new TrousseauVote());
        vote.setItem(item);
        vote.setCollaborator(col);
        vote.setReaction(req.getReaction());
        vote.setNote(req.getNote());
        voteRepo.save(vote);

        // Recompute counts after upsert
        List<TrousseauVote> allVotes = voteRepo.findAllByItem_Id(itemId);
        Map<String, Long> counts = allVotes.stream()
                .collect(Collectors.groupingBy(v -> v.getReaction().name(), Collectors.counting()));
        for (VoteReaction r : VoteReaction.values()) counts.putIfAbsent(r.name(), 0L);

        VoteResponse response = VoteResponse.builder().itemId(itemId).voteCounts(counts).build();
        // Push live update to board owner
        sseService.publish(item.getCeremony().getBoard().getId(), "VOTE_CAST", response);
        return response;
    }

    // ──────────────────────── Cart Conversion ─────────────────────────────────

    @Transactional
    public CartConversionResult convertToCart(Long userId, Long boardId, Long ceremonyId,
                                              CartConversionRequest req, String userEmail) {
        resolveOwnedBoard(boardId, userId);
        ceremonyRepo.findByIdAndBoard_Id(ceremonyId, boardId)
                .orElseThrow(() -> new ResourceNotFoundException("Ceremony", "id", ceremonyId));

        int converted = 0;
        int skipped = 0;
        BigDecimal total = BigDecimal.ZERO;
        List<String> reasons = new ArrayList<>();

        for (Long itemId : req.getItemIds()) {
            Optional<TrousseauItem> opt = itemRepo.findByIdAndCeremony_Id(itemId, ceremonyId);
            if (opt.isEmpty()) {
                skipped++;
                reasons.add("Item " + itemId + " not found in ceremony.");
                continue;
            }
            TrousseauItem item = opt.get();
            // Re-check product validity at conversion time — never trust cached state
            Long productId = NullSafety.requirePresent(item.getProduct().getId(), "Product id must not be null");
            Product p = productRepo.findById(productId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));
            if (!p.getActive() || p.getTotalStock() <= 0) {
                skipped++;
                reasons.add(p.getName() + " is no longer available.");
                continue;
            }
            CartItemRequest cartReq = CartItemRequest.builder()
                    .productId(p.getId())
                    .quantity(item.getQuantity())
                    .build();
            try {
                cartService.addToCart(userEmail, cartReq);
                total = total.add(p.getEffectivePrice().multiply(BigDecimal.valueOf(item.getQuantity())));
                converted++;
            } catch (Exception e) {
                skipped++;
                reasons.add("Could not add '" + p.getName() + "' to cart: " + e.getMessage());
            }
        }

        return CartConversionResult.builder()
                .convertedCount(converted)
                .skippedCount(skipped)
                .skippedReasons(reasons)
                .totalPrice(total)
                .build();
    }

    // ──────────────────────────── Helpers ────────────────────────────────────

    @Transactional(readOnly = true)
    public void verifyBoardOwnership(Long userId, Long boardId) {
        resolveOwnedBoard(boardId, userId);
    }

    private User resolveUser(Long userId) {
        Long nonNullUserId = NullSafety.requireNonNull(userId, "userId");
        return userRepo.findById(nonNullUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", nonNullUserId));
    }

    private TrousseauBoard resolveOwnedBoard(Long boardId, Long userId) {
        return boardRepo.findByIdAndOwner_Id(boardId, userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Trousseau board " + boardId + " not found or access denied."));
    }

    private String generateSecureToken() {
        byte[] bytes = new byte[32]; // 256-bit token
        new SecureRandom().nextBytes(bytes);
        StringBuilder sb = new StringBuilder(64);
        for (byte b : bytes) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}
