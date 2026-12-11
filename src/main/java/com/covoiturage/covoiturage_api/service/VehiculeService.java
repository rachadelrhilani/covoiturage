package com.covoiturage.covoiturage_api.service;

import com.covoiturage.covoiturage_api.dto.request.VehiculeRequest;
import com.covoiturage.covoiturage_api.dto.response.VehiculeResponse;
import com.covoiturage.covoiturage_api.entity.Utilisateur;

import java.util.List;

public interface VehiculeService {

    VehiculeResponse ajouterVehicule(Utilisateur utilisateur, VehiculeRequest request);

    VehiculeResponse modifierVehicule(Long id, Utilisateur utilisateur, VehiculeRequest request);

    VehiculeResponse consulterVehicule(Long id, Utilisateur utilisateur);

    List<VehiculeResponse> listerVehiculesConducteur(Utilisateur utilisateur);

    void supprimerVehicule(Long id, Utilisateur utilisateur);
}