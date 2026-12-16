package com.covoiturage.covoiturage_api.paiement.service;

import com.covoiturage.covoiturage_api.entity.Utilisateur;
import com.covoiturage.covoiturage_api.paiement.dto.PaiementRequest;
import com.covoiturage.covoiturage_api.paiement.dto.PaiementResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface PaiementService {


    PaiementResponse consulterPaiement(Long paiementId, Utilisateur utilisateur);

    PaiementResponse payer(Utilisateur utilisateur, PaiementRequest request);

    Page<PaiementResponse> listerMesPaiements(Utilisateur utilisateur, Pageable pageable);

    PaiementResponse rembourser(Long paiementId, Utilisateur utilisateur);
}
