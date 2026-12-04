package co.edu.unicauca.saberpro.user.domain.ports.outbound;

import co.edu.unicauca.saberpro.user.domain.model.enmRole;
import java.util.UUID;

/** Provisiona las cuentas de inicio de sesión en el proveedor de identidad. */
public interface IIdentityProviderPort {
    UUID opCreateUser(String prmUsername, String prmEmail, String prmPassword, enmRole prmRole);
    UUID opEnsureUser(String prmUsername, String prmEmail, String prmPassword, enmRole prmRole,
                      boolean prmEnabled);
    void opUpdateUser(String prmUsername, String prmEmail, String prmPassword, enmRole prmRole,
                      boolean prmEnabled);
    void opDeactivateUser(String prmUsername);
}
