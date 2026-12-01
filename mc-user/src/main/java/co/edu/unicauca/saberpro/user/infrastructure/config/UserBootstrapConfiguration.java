package co.edu.unicauca.saberpro.user.infrastructure.config;

import co.edu.unicauca.saberpro.user.domain.model.clsUser;
import co.edu.unicauca.saberpro.user.domain.model.enmRole;
import co.edu.unicauca.saberpro.user.domain.ports.outbound.IIdentityProviderPort;
import co.edu.unicauca.saberpro.user.domain.ports.outbound.IPasswordHashPort;
import co.edu.unicauca.saberpro.user.domain.ports.outbound.IUserRepositoryPort;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Crea y sincroniza el primer ADMIN cuando se entrega explícitamente por entorno. */
@Configuration
public class UserBootstrapConfiguration {
    @Bean
    CommandLineRunner opSeedAdministrator(IUserRepositoryPort prmRepository, IPasswordHashPort prmPasswordHash,
            IIdentityProviderPort prmIdentityProvider,
            @Value("${bootstrap.admin.username:}") String prmUsername,
            @Value("${bootstrap.admin.password:}") String prmPassword,
            @Value("${bootstrap.admin.email:}") String prmEmail) {
        return args -> {
            boolean seedAdministrator = !prmUsername.isBlank() || !prmPassword.isBlank() || !prmEmail.isBlank();
            if (seedAdministrator && (prmUsername.isBlank() || prmPassword.length() < 8 || prmEmail.isBlank())) {
                throw new IllegalStateException("La semilla ADMIN requiere username, email y contraseña de al menos ocho caracteres");
            }

            String seededUsername = null;
            if (seedAdministrator) {
                String username = prmUsername.trim();
                String email = prmEmail.trim();
                UUID identityId = prmIdentityProvider.opEnsureUser(username, email, prmPassword, enmRole.ADMIN, true);
                clsUser administrator = prmRepository.opFindByUsername(username)
                        .orElseGet(() -> clsUser.opCreate(UUID.randomUUID(), username,
                                prmPasswordHash.opHash(prmPassword), email, enmRole.ADMIN));
                administrator.opUpdate(email, enmRole.ADMIN, null);
                administrator.opSetIdentityId(identityId);
                administrator.opActivate();
                prmRepository.opSave(administrator);
                seededUsername = username;
            }

            for (clsUser user : prmRepository.opFindAll()) {
                if (user.getUsername().equals(seededUsername)) continue;
                UUID identityId = prmIdentityProvider.opEnsureUser(user.getUsername(), user.getEmail(), null,
                        user.getRole(), user.isActive());
                if (!identityId.equals(user.getIdentityId())) {
                    user.opSetIdentityId(identityId);
                    prmRepository.opSave(user);
                }
            }
        };
    }
}