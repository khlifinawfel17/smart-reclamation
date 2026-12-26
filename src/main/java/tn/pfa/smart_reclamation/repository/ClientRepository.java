package tn.pfa.smart_reclamation.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import tn.pfa.smart_reclamation.entity.Client;

public interface ClientRepository extends JpaRepository<Client, Long> {

    Optional<Client> findByEmail(String email);

    // Liste : le telephone n'est pas unique dans l'entite Client
    List<Client> findByPhone(String phone);
}