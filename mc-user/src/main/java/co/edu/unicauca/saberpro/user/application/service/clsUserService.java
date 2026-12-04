package co.edu.unicauca.saberpro.user.application.service;

import co.edu.unicauca.saberpro.user.domain.exception.clsUserException;
import co.edu.unicauca.saberpro.user.domain.model.clsUser;
import co.edu.unicauca.saberpro.user.domain.ports.inbound.IUserUseCase;
import co.edu.unicauca.saberpro.user.domain.ports.outbound.IEventPublisherPort;
import co.edu.unicauca.saberpro.user.domain.ports.outbound.IIdentityProviderPort;
import co.edu.unicauca.saberpro.user.domain.ports.outbound.IPasswordHashPort;
import co.edu.unicauca.saberpro.user.domain.ports.outbound.IUserRepositoryPort;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

public class clsUserService implements IUserUseCase {
    private final IUserRepositoryPort attRepository;
    private final IPasswordHashPort attPasswordHash;
    private final IEventPublisherPort attEvents;
    private final IIdentityProviderPort attIdentityProvider;

    public clsUserService(IUserRepositoryPort prmRepository, IPasswordHashPort prmPasswordHash,
                          IEventPublisherPort prmEvents, IIdentityProviderPort prmIdentityProvider) {
        attRepository = prmRepository;
        attPasswordHash = prmPasswordHash;
        attEvents = prmEvents;
        attIdentityProvider = prmIdentityProvider;
    }

    @Override
    @Transactional
    public rpsUser opRegister(rqtUser prmRequest, UUID prmActorId) {
        opValidateUser(prmRequest, true);
        if (attRepository.opExistsByUsername(prmRequest.username().trim())) {
            throw new clsUserException(409, "El nombre de usuario ya está registrado");
        }
        String username = prmRequest.username().trim();
        String email = prmRequest.email().trim();
        UUID identityId = attIdentityProvider.opCreateUser(username, email, prmRequest.password(), prmRequest.role());
        clsUser user = clsUser.opCreate(UUID.randomUUID(), username,
                attPasswordHash.opHash(prmRequest.password()), email, prmRequest.role());
        user.opSetIdentityId(identityId);
        user = attRepository.opSave(user);
        attEvents.opSendEmail("user.registered", prmActorId, identityId, user.getEmail(),
                "user.registered", Map.of("username", user.getUsername()));
        return opToResponse(user);
    }

    @Override
    public rpsUser opFindById(UUID prmId) { return opToResponse(opFindUser(prmId)); }

    @Override
    public List<rpsUser> opFindAll() { return attRepository.opFindAll().stream().map(this::opToResponse).toList(); }

    @Override
    @Transactional
    public rpsUser opUpdate(UUID prmId, rqtUser prmRequest, UUID prmActorId) {
        opValidateUser(prmRequest, false);
        clsUser user = opFindUser(prmId);
        if (prmRequest.password() != null && !prmRequest.password().isBlank()) {
            opValidatePassword(prmRequest.password());
        }
        user.opUpdate(prmRequest.email().trim(), prmRequest.role(),
                prmRequest.password() == null || prmRequest.password().isBlank()
                        ? null : attPasswordHash.opHash(prmRequest.password()));
        user = attRepository.opSave(user);
        attIdentityProvider.opUpdateUser(user.getUsername(), prmRequest.email().trim(),
                prmRequest.password(), prmRequest.role(), user.isActive());
        attEvents.opSendAudit("user.updated", prmActorId, user.getId(), Map.of("role", user.getRole().name()));
        return opToResponse(user);
    }

    @Override
    @Transactional
    public void opDeactivate(UUID prmId, UUID prmActorId) {
        clsUser user = opFindUser(prmId);
        user.opDeactivate();
        attRepository.opSave(user);
        attIdentityProvider.opDeactivateUser(user.getUsername());
        attEvents.opSendAudit("user.deactivated", prmActorId, user.getId(), Map.of("active", false));
    }

    @Override
    public String opFindEmail(UUID prmId) {
        return attRepository.opFindByIdentityId(prmId)
                .or(() -> attRepository.opFindById(prmId))
                .orElseThrow(() -> new clsUserException(404, "No existe el usuario solicitado"))
                .getEmail();
    }

    @Override
    public rpsUser opToResponse(clsUser prmUser) {
        return new rpsUser(prmUser.getId(), prmUser.getUsername(), prmUser.getEmail(),
                prmUser.getRole(), prmUser.isActive());
    }

    private clsUser opFindUser(UUID prmId) {
        return attRepository.opFindById(prmId)
                .orElseThrow(() -> new clsUserException(404, "No existe el usuario solicitado"));
    }

    private void opValidateUser(rqtUser prmRequest, boolean prmPasswordRequired) {
        if (prmRequest == null || prmRequest.username() == null || prmRequest.username().isBlank()
                || prmRequest.email() == null || prmRequest.email().isBlank() || prmRequest.role() == null) {
            throw new clsUserException("Usuario, correo y rol son obligatorios");
        }
        if (prmPasswordRequired) opValidatePassword(prmRequest.password());
    }

    private void opValidatePassword(String prmPassword) {
        if (prmPassword == null || prmPassword.length() < 8) {
            throw new clsUserException("La contraseña debe tener al menos ocho caracteres");
        }
    }
}