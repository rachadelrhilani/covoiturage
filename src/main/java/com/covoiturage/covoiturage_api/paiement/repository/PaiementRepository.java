package com.covoiturage.covoiturage_api.paiement.repository;

import com.covoiturage.covoiturage_api.paiement.entity.Paiement;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaiementRepository extends JpaRepository<Paiement, Long> {

    boolean existsByReservationId(Long reservationId);
}
