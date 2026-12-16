package com.sareekart.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sareekart.util.NullSafety;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Manages Server-Sent Event (SSE) subscriptions keyed by boardId.
 * Allows the Trousseau studio to receive live updates (votes, new items)
 * without a WebSocket dependency.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TrousseauSseService {

    private final Map<Long, List<SseEmitter>> emitters = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper;

    /** Board owner subscribes to live events for their board. */
    public SseEmitter subscribe(Long boardId) {
        SseEmitter emitter = new SseEmitter(Long.MAX_VALUE);
        emitters.computeIfAbsent(boardId, k -> new CopyOnWriteArrayList<>()).add(emitter);

        emitter.onCompletion(() -> remove(boardId, emitter));
        emitter.onTimeout(() -> remove(boardId, emitter));
        emitter.onError(e -> remove(boardId, emitter));

        // Send an initial heartbeat so the client knows it's connected
        try {
            emitter.send(SseEmitter.event().name("CONNECTED").data("{\"boardId\":" + boardId + "}"));
        } catch (IOException e) {
            log.warn("Could not send initial SSE heartbeat to board {}", boardId);
        }
        return emitter;
    }

    /** Publish a named event to all active subscribers of the given board. */
    public void publish(Long boardId, String eventName, Object payload) {
        List<SseEmitter> boardEmitters = emitters.get(boardId);
        if (boardEmitters == null || boardEmitters.isEmpty()) return;

        String data;
        try {
            data = objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            log.error("Could not serialize SSE payload", e);
            return;
        }

        List<SseEmitter> dead = new CopyOnWriteArrayList<>();
        for (SseEmitter emitter : boardEmitters) {
            try {
                emitter.send(SseEmitter.event()
                    .name(NullSafety.requireNonNull(eventName, "eventName"))
                    .data(NullSafety.requirePresent(data, "SSE payload")));
            } catch (IOException e) {
                dead.add(emitter);
            }
        }
        boardEmitters.removeAll(dead);
    }

    private void remove(Long boardId, SseEmitter emitter) {
        List<SseEmitter> list = emitters.get(boardId);
        if (list != null) list.remove(emitter);
    }
}
