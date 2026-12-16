package com.sareekart.repository;

import com.sareekart.entity.TrousseauCeremony;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TrousseauCeremonyRepository extends JpaRepository<TrousseauCeremony, Long> {

    List<TrousseauCeremony> findAllByBoard_IdOrderByCreatedAtAsc(Long boardId);

    Optional<TrousseauCeremony> findByIdAndBoard_Id(Long ceremonyId, Long boardId);
}
