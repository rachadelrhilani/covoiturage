package com.covoiturage.covoiturage_api.entity;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UtilisateurTest {

    @Test
    void enabledDefaultsToTrue() {
        assertThat(Utilisateur.builder().build().isEnabled()).isTrue();
    }

    @Test
    void disabledUserIsNotEnabled() {
        assertThat(Utilisateur.builder().enabled(false).build().isEnabled()).isFalse();
    }
}