package co.edu.unicauca.saberpro.gateway;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * KeycloakRoles extrae el atributo de role contenido en el JWT en el apartado "resource_access": {"security":{"roles": [ROLE]}, 
*/
final class KeycloakRoles {
    private static final String attCLIENT_ID = "security";
    private static final Set<String> attAppRoles = Set.of("ADMIN", "STUDENT", "REVIEWER", "AUTHOR", "TEACHER");
    
    private KeycloakRoles() { }

        static List<String> opRoles(Jwt prmJwt) {
        Set<String> found = new LinkedHashSet<>();
        opCollect(prmJwt.getClaim("realm_access"), found);
        Object resourceAccess = prmJwt.getClaim("resource_access");
        if (resourceAccess instanceof Map<?, ?> clients) {
            opCollect(clients.get(attCLIENT_ID), found);
        }
        return found.stream().filter(attAppRoles::contains).sorted().toList();
    }

    private static void opCollect(Object prmAccess, Set<String> prmTarget) {
        if (prmAccess instanceof Map<?, ?> map && map.get("roles") instanceof Collection<?> roles) {
            roles.forEach(role -> prmTarget.add(String.valueOf(role)));
        }
    }
}
