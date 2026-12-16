package com.sareekart.repository;

import com.sareekart.entity.TrousseauCollaborator;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface TrousseauCollaboratorRepository extends JpaRepository<TrousseauCollaborator, Long> {

    List<TrousseauCollaborator> findAllByBoard_Id(Long boardId);

    Optional<TrousseauCollaborator> findByIdAndBoard_Id(Long collaboratorId, Long boardId);

    Optional<TrousseauCollaborator> findByShareTokenAndTokenExpiresAtAfter(String token, LocalDateTime now);
}
