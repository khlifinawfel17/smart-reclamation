package tn.pfa.smart_reclamation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import tn.pfa.smart_reclamation.enums.Role;

@Entity
@Table(name = "app_users")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    // 100 caracteres : un hash BCrypt en fait 60, on garde de la marge
    @Column(nullable = false, length = 100)
    private String password;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(nullable = false)
    private boolean enabled = true;

    // Renseigne uniquement pour un compte CLIENT, null pour ADMIN et EMPLOYEE.
    // unique = true : un Client ne peut etre rattache qu'a un seul compte.
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id", unique = true)
    private Client client;

    // Garde-fou : un CLIENT doit avoir un Client, les autres roles n'en ont pas
    @PrePersist
    @PreUpdate
    private void checkRoleAndClient() {
        if (role == Role.CLIENT && client == null) {
            throw new IllegalStateException("Un compte CLIENT doit etre lie a un Client");
        }
        if (role != Role.CLIENT && client != null) {
            throw new IllegalStateException("Seul un compte CLIENT peut etre lie a un Client");
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public Client getClient() { return client; }
    public void setClient(Client client) { this.client = client; }
}