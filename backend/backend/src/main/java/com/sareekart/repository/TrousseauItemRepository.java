package com.sareekart.repository;

import com.sareekart.entity.TrousseauItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TrousseauItemRepository extends JpaRepository<TrousseauItem, Long> {

    List<TrousseauItem> findAllByCeremony_IdOrderByCreatedAtAsc(Long ceremonyId);

    Optional<TrousseauItem> findByIdAndCeremony_Id(Long itemId, Long ceremonyId);

    boolean existsByCeremony_IdAndProduct_Id(Long ceremonyId, Long productId);
}
