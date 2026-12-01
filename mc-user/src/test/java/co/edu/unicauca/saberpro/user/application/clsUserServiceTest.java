package co.edu.unicauca.saberpro.user.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import co.edu.unicauca.saberpro.user.application.service.clsUserService;
import co.edu.unicauca.saberpro.user.domain.exception.clsUserException;
import co.edu.unicauca.saberpro.user.domain.model.clsUser;
import co.edu.unicauca.saberpro.user.domain.model.enmRole;
import co.edu.unicauca.saberpro.user.domain.ports.inbound.IUserUseCase;
import co.edu.unicauca.saberpro.user.domain.ports.outbound.IEventPublisherPort;
import co.edu.unicauca.saberpro.user.domain.ports.outbound.IIdentityProviderPort;
import co.edu.unicauca.saberpro.user.domain.ports.outbound.IPasswordHashPort;
import co.edu.unicauca.saberpro.user.domain.ports.outbound.IUserRepositoryPort;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class clsUserServiceTest {
    @Test
    void registersHashedUserAndPublishesWelcomeEvent() {
        Fixture fixture = new Fixture();
        IUserUseCase.rpsUser response = fixture.service.opRegister(
                new IUserUseCase.rqtUser("ana", "password1", "ana@example.test", enmRole.AUTHOR), UUID.randomUUID());

        assertEquals("ana", response.username());
        assertEquals(1, fixture.events.emails);
        assertEquals(1, fixture.identities.creates);
        clsUser storedUser = fixture.repository.users.get(response.id());
        assertEquals("hashed:password1", storedUser.getPasswordHash());
        assertEquals(storedUser.getIdentityId(), fixture.events.emailRecipient);
    }

    @Test
    void duplicateUsernameReturnsConflict() {
        Fixture fixture = new Fixture();
        fixture.service.opRegister(new IUserUseCase.rqtUser("ana", "password1", "ana@example.test", enmRole.AUTHOR), UUID.randomUUID());

        clsUserException exception = assertThrows(clsUserException.class, () -> fixture.service.opRegister(
                new IUserUseCase.rqtUser("ana", "password2", "other@example.test", enmRole.STUDENT), UUID.randomUUID()));

        assertEquals(409, exception.getStatus());
        assertEquals(1, fixture.identities.creates);
    }

    @Test
    void updatesAndDeactivatesIdentityProviderAccount() {
        Fixture fixture = new Fixture();
        UUID actorId = UUID.randomUUID();
        IUserUseCase.rpsUser created = fixture.service.opRegister(
                new IUserUseCase.rqtUser("ana", "password1", "ana@example.test", enmRole.AUTHOR), actorId);

        fixture.service.opUpdate(created.id(),
                new IUserUseCase.rqtUser("ana", null, "ana.new@example.test", enmRole.REVIEWER), actorId);
        fixture.service.opDeactivate(created.id(), actorId);

        assertEquals(1, fixture.identities.updates);
        assertEquals(1, fixture.identities.deactivations);
    }



    private static final class Fixture {
        private final InMemoryUsers repository = new InMemoryUsers();
        private final EventCounter events = new EventCounter();
        private final IdentityCounter identities = new IdentityCounter();
        private final clsUserService service = new clsUserService(repository,
                new IPasswordHashPort() {
                    @Override public String opHash(String prmPassword) { return "hashed:" + prmPassword; }
                    @Override public boolean opMatches(String prmPassword, String prmHash) { return prmHash.equals("hashed:" + prmPassword); }
                }, events, identities);
    }

    private static final class InMemoryUsers implements IUserRepositoryPort {
        private final Map<UUID, clsUser> users = new HashMap<>();
        @Override public clsUser opSave(clsUser prmUser) { users.put(prmUser.getId(), prmUser); return prmUser; }
        @Override public Optional<clsUser> opFindById(UUID prmId) { return Optional.ofNullable(users.get(prmId)); }
        @Override public Optional<clsUser> opFindByIdentityId(UUID prmIdentityId) {
            return users.values().stream().filter(user -> prmIdentityId.equals(user.getIdentityId())).findFirst();
        }
        @Override public Optional<clsUser> opFindByUsername(String prmUsername) {
            return users.values().stream().filter(user -> user.getUsername().equals(prmUsername)).findFirst();
        }
        @Override public List<clsUser> opFindAll() { return new ArrayList<>(users.values()); }
        @Override public boolean opExistsByUsername(String prmUsername) { return opFindByUsername(prmUsername).isPresent(); }
    }

    private static final class EventCounter implements IEventPublisherPort {
        private int audits;
        private int emails;
        private UUID emailRecipient;
        @Override public void opSendAudit(String prmEventType, UUID prmActorId, UUID prmEntityId, Map<String, Object> prmDetail) { audits++; }
        @Override public void opSendEmail(String prmEventType, UUID prmActorId, UUID prmRecipientId, String prmEmail,
                                          String prmTemplate, Map<String, Object> prmVariables) {
            emails++;
            emailRecipient = prmRecipientId;
        }
    }

    private static final class IdentityCounter implements IIdentityProviderPort {
        private int creates;
        private int updates;
        private int deactivations;
        @Override public UUID opCreateUser(String prmUsername, String prmEmail, String prmPassword, enmRole prmRole) {
            creates++;
            return UUID.nameUUIDFromBytes(prmUsername.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        @Override public UUID opEnsureUser(String prmUsername, String prmEmail, String prmPassword, enmRole prmRole,
                                           boolean prmEnabled) {
            return UUID.nameUUIDFromBytes(prmUsername.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        @Override public void opUpdateUser(String prmUsername, String prmEmail, String prmPassword, enmRole prmRole,
                                           boolean prmEnabled) { updates++; }
        @Override public void opDeactivateUser(String prmUsername) { deactivations++; }
    }
}