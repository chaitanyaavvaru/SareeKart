package com.sareekart.repository;

import com.sareekart.entity.TrousseauBoard;
import com.sareekart.entity.enums.BoardStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TrousseauBoardRepository extends JpaRepository<TrousseauBoard, Long> {

    Optional<TrousseauBoard> findByIdAndOwner_Id(Long boardId, Long userId);

    List<TrousseauBoard> findAllByOwner_IdAndStatus(Long userId, BoardStatus status);

    boolean existsByOwner_IdAndStatus(Long userId, BoardStatus status);
}
