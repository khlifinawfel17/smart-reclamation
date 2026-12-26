package tn.pfa.smart_reclamation.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import tn.pfa.smart_reclamation.entity.AppUser;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from AppUser u where u.id=?1")
    Optional<AppUser> findForUpdate(Long id);

    Optional<AppUser> findByUsername(String username);

    Optional<AppUser> findByEmail(String email);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);
}