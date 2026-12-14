package com.covoiturage.covoiturage_api.paiement.mapper;

import com.covoiturage.covoiturage_api.paiement.dto.PaiementRequest;
import com.covoiturage.covoiturage_api.paiement.dto.PaiementResponse;
import com.covoiturage.covoiturage_api.paiement.entity.Paiement;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface PaiementMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "statut", ignore = true)
    Paiement toEntity(PaiementRequest request);

    PaiementResponse toResponse(Paiement paiement);
}
