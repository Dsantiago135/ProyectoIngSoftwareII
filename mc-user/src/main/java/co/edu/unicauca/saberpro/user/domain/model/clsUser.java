package co.edu.unicauca.saberpro.user.domain.model;

import java.time.Instant;
import java.util.UUID;

public final class clsUser {
    private final UUID attId;
    private UUID attIdentityId;
    private final String attUsername;
    private String attPasswordHash;
    private String attEmail;
    private enmRole attRole;
    private boolean attActive;
    private final Instant attCreatedAt;

    private clsUser(UUID prmId, UUID prmIdentityId, String prmUsername, String prmPasswordHash, String prmEmail,
                    enmRole prmRole, boolean prmActive, Instant prmCreatedAt) {
        attId = prmId;
        attIdentityId = prmIdentityId;
        attUsername = prmUsername;
        attPasswordHash = prmPasswordHash;
        attEmail = prmEmail;
        attRole = prmRole;
        attActive = prmActive;
        attCreatedAt = prmCreatedAt;
    }

    public static clsUser opCreate(UUID prmId, String prmUsername, String prmPasswordHash, String prmEmail,
                                   enmRole prmRole) {
        return new clsUser(prmId, null, prmUsername, prmPasswordHash, prmEmail, prmRole, true, Instant.now());
    }

    public static clsUser opRebuild(UUID prmId, UUID prmIdentityId, String prmUsername, String prmPasswordHash, String prmEmail,
                                    enmRole prmRole, boolean prmActive, Instant prmCreatedAt) {
        return new clsUser(prmId, prmIdentityId, prmUsername, prmPasswordHash, prmEmail, prmRole, prmActive, prmCreatedAt);
    }

    public void opSetIdentityId(UUID prmIdentityId) { attIdentityId = prmIdentityId; }
    public void opActivate() { attActive = true; }
    public void opUpdate(String prmEmail, enmRole prmRole, String prmPasswordHash) {
        attEmail = prmEmail;
        attRole = prmRole;
        if (prmPasswordHash != null) {
            attPasswordHash = prmPasswordHash;
        }
    }

    public void opDeactivate() { attActive = false; }
    public UUID getId() { return attId; }
    public UUID getIdentityId() { return attIdentityId; }
    public String getUsername() { return attUsername; }
    public String getPasswordHash() { return attPasswordHash; }
    public String getEmail() { return attEmail; }
    public enmRole getRole() { return attRole; }
    public boolean isActive() { return attActive; }
    public Instant getCreatedAt() { return attCreatedAt; }
}