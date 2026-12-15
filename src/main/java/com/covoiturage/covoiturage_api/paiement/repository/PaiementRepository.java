package com.covoiturage.covoiturage_api.paiement.repository;

import com.covoiturage.covoiturage_api.paiement.entity.Paiement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaiementRepository extends JpaRepository<Paiement, Long> {

    boolean existsByReservationId(Long reservationId);

    Page<Paiement> findByReservationIdIn(List<Long> reservationIds, Pageable pageable);
}
