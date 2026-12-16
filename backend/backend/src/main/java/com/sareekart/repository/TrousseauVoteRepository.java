package com.sareekart.repository;

import com.sareekart.entity.TrousseauVote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TrousseauVoteRepository extends JpaRepository<TrousseauVote, Long> {

    List<TrousseauVote> findAllByItem_Id(Long itemId);

    Optional<TrousseauVote> findByItem_IdAndCollaborator_Id(Long itemId, Long collaboratorId);
}
