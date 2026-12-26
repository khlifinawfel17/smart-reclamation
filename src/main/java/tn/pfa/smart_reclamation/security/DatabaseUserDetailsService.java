package tn.pfa.smart_reclamation.security;

import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;
import tn.pfa.smart_reclamation.repository.AppUserRepository;

@Service
public class DatabaseUserDetailsService implements UserDetailsService {
    private final AppUserRepository users;

    public DatabaseUserDetailsService(AppUserRepository users) {
        this.users = users;
    }

    @Override
    public Account loadUserByUsername(String username) {
        var user = users.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("Compte indisponible."));
        var details = User.withUsername(user.getUsername()).password(user.getPassword())
                .roles(user.getRole().name()).disabled(!user.isEnabled()).build();
        return new Account(user.getId(), details);
    }

    public static final class Account extends User {
        private final long id;

        private Account(long id, UserDetails details) {
            super(details.getUsername(), details.getPassword(), details.isEnabled(), true, true, true,
                    details.getAuthorities());
            this.id = id;
        }

        public long id() { return id; }
    }
}
