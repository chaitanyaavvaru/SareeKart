package com.sareekart.controller;

import com.sareekart.dto.common.ApiResponse;
import com.sareekart.dto.trousseau.*;
import com.sareekart.exception.ResourceNotFoundException;
import com.sareekart.repository.UserRepository;
import com.sareekart.service.TrousseauService;
import com.sareekart.service.TrousseauSseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/trousseau")
@RequiredArgsConstructor
@Tag(name = "Trousseau", description = "Collaborative Trousseau Board APIs")
public class TrousseauController {

    private final TrousseauService trousseauService;
    private final TrousseauSseService sseService;
    private final UserRepository userRepository;

    // ─── Board ───────────────────────────────────────────────────────────────

    @PostMapping("/boards")
    @Operation(summary = "Create a new trousseau board")
    public ResponseEntity<ApiResponse<BoardResponse>> createBoard(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody CreateBoardRequest req) {
        Long userId = resolveUserId(userDetails);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Board created", trousseauService.createBoard(userId, req)));
    }

    @GetMapping("/boards/mine")
    @Operation(summary = "Get my active trousseau board")
    public ResponseEntity<ApiResponse<BoardResponse>> getMyBoard(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(trousseauService.getMyBoard(resolveUserId(userDetails))));
    }

    @PutMapping("/boards/{boardId}")
    @Operation(summary = "Update board metadata")
    public ResponseEntity<ApiResponse<BoardResponse>> updateBoard(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long boardId,
            @Valid @RequestBody UpdateBoardRequest req) {
        Long userId = resolveUserId(userDetails);
        return ResponseEntity.ok(ApiResponse.success("Board updated",
                trousseauService.updateBoard(userId, boardId, req)));
    }

    @DeleteMapping("/boards/{boardId}")
    @Operation(summary = "Archive / deactivate board")
    public ResponseEntity<ApiResponse<Void>> archiveBoard(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long boardId) {
        trousseauService.archiveBoard(resolveUserId(userDetails), boardId);
        return ResponseEntity.ok(ApiResponse.success("Board archived", null));
    }

    // ─── Ceremonies ──────────────────────────────────────────────────────────

    @PostMapping("/boards/{boardId}/ceremonies")
    @Operation(summary = "Add a ceremony to a board")
    public ResponseEntity<ApiResponse<CeremonyResponse>> addCeremony(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long boardId,
            @Valid @RequestBody CreateCeremonyRequest req) {
        Long userId = resolveUserId(userDetails);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Ceremony added",
                        trousseauService.addCeremony(userId, boardId, req)));
    }

    @DeleteMapping("/boards/{boardId}/ceremonies/{ceremonyId}")
    @Operation(summary = "Remove a ceremony from a board")
    public ResponseEntity<ApiResponse<Void>> removeCeremony(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long boardId,
            @PathVariable Long ceremonyId) {
        trousseauService.removeCeremony(resolveUserId(userDetails), boardId, ceremonyId);
        return ResponseEntity.ok(ApiResponse.success("Ceremony removed", null));
    }

    // ─── Items ───────────────────────────────────────────────────────────────

    @PostMapping("/boards/{boardId}/ceremonies/{ceremonyId}/items")
    @Operation(summary = "Add a catalog-backed product to a ceremony")
    public ResponseEntity<ApiResponse<ItemResponse>> addItem(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long boardId,
            @PathVariable Long ceremonyId,
            @Valid @RequestBody AddItemRequest req) {
        Long userId = resolveUserId(userDetails);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Item added",
                        trousseauService.addItem(userId, boardId, ceremonyId, req)));
    }

    @DeleteMapping("/boards/{boardId}/ceremonies/{ceremonyId}/items/{itemId}")
    @Operation(summary = "Remove an item from a ceremony")
    public ResponseEntity<ApiResponse<Void>> removeItem(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long boardId,
            @PathVariable Long ceremonyId,
            @PathVariable Long itemId) {
        trousseauService.removeItem(resolveUserId(userDetails), boardId, ceremonyId, itemId);
        return ResponseEntity.ok(ApiResponse.success("Item removed", null));
    }

    // ─── Collaborators ───────────────────────────────────────────────────────

    @PostMapping("/boards/{boardId}/collaborators")
    @Operation(summary = "Add a collaborator (family member) to a board")
    public ResponseEntity<ApiResponse<CollaboratorResponse>> addCollaborator(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long boardId,
            @Valid @RequestBody AddCollaboratorRequest req) {
        Long userId = resolveUserId(userDetails);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Collaborator added",
                        trousseauService.addCollaborator(userId, boardId, req)));
    }

    @DeleteMapping("/boards/{boardId}/collaborators/{collaboratorId}")
    @Operation(summary = "Revoke collaborator access")
    public ResponseEntity<ApiResponse<Void>> revokeCollaborator(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long boardId,
            @PathVariable Long collaboratorId) {
        trousseauService.revokeCollaborator(resolveUserId(userDetails), boardId, collaboratorId);
        return ResponseEntity.ok(ApiResponse.success("Collaborator revoked", null));
    }

    // ─── Public Share & Voting ───────────────────────────────────────────────

    @GetMapping("/share/{token}")
    @Operation(summary = "Token-gated public board view for family collaborators")
    public ResponseEntity<ApiResponse<BoardResponse>> getSharedView(@PathVariable String token) {
        return ResponseEntity.ok(ApiResponse.success(trousseauService.getSharedView(token)));
    }

    @PostMapping("/share/{token}/vote/{itemId}")
    @Operation(summary = "Cast or update a vote on a trousseau item")
    public ResponseEntity<ApiResponse<VoteResponse>> castVote(
            @PathVariable String token,
            @PathVariable Long itemId,
            @Valid @RequestBody CastVoteRequest req) {
        return ResponseEntity.ok(ApiResponse.success("Vote recorded",
                trousseauService.castVote(token, itemId, req)));
    }

    // ─── Cart Conversion ─────────────────────────────────────────────────────

    @PostMapping("/boards/{boardId}/ceremonies/{ceremonyId}/cart")
    @Operation(summary = "Convert selected ceremony items to cart")
    public ResponseEntity<ApiResponse<CartConversionResult>> convertToCart(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long boardId,
            @PathVariable Long ceremonyId,
            @Valid @RequestBody CartConversionRequest req) {
        Long userId = resolveUserId(userDetails);
        CartConversionResult result = trousseauService.convertToCart(
                userId, boardId, ceremonyId, req, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Conversion complete", result));
    }

    // ─── SSE Stream ──────────────────────────────────────────────────────────

    @GetMapping(value = "/boards/{boardId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Subscribe to live board updates via Server-Sent Events")
    public ResponseEntity<SseEmitter> streamBoardEvents(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long boardId) {
        try {
            Long userId = resolveUserId(userDetails);
            trousseauService.verifyBoardOwnership(userId, boardId);
            return ResponseEntity.ok(sseService.subscribe(boardId));
        } catch (ResourceNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }

    // ─── Helper ─────────────────────────────────────────────────────────────

    private Long resolveUserId(UserDetails userDetails) {
        return userRepository.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new com.sareekart.exception.ResourceNotFoundException(
                        "User", "email", userDetails.getUsername()))
                .getId();
    }
}
