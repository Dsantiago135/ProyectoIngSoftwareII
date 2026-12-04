package co.edu.unicauca.saberpro.user.infrastructure.adapter.out.identity;

import co.edu.unicauca.saberpro.user.domain.exception.clsUserException;
import co.edu.unicauca.saberpro.user.domain.model.enmRole;
import co.edu.unicauca.saberpro.user.domain.ports.outbound.IIdentityProviderPort;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.URI;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

/** Administra las credenciales y los roles de Saber Pro en Keycloak. */
@Component
public class clsKeycloakAdminAdapter implements IIdentityProviderPort {
    private static final Set<String> attApplicationRoles = EnumSet.allOf(enmRole.class).stream()
            .map(Enum::name).collect(Collectors.toUnmodifiableSet());

    private final RestClient attRestClient;
    private final String attBaseUrl;
    private final String attRealm;
    private final String attClientId;
    private final String attClientSecret;

    public clsKeycloakAdminAdapter(RestClient.Builder prmRestClientBuilder,
            @Value("${keycloak.admin.base-url:http://localhost:8080}") String prmBaseUrl,
            @Value("${keycloak.admin.realm:SaberPro}") String prmRealm,
            @Value("${keycloak.admin.client-id:saberpro-admin}") String prmClientId,
            @Value("${keycloak.admin.client-secret:}") String prmClientSecret) {
        attBaseUrl = prmBaseUrl.replaceAll("/+$", "");
        attRealm = prmRealm;
        attClientId = prmClientId;
        attClientSecret = prmClientSecret;
        attRestClient = prmRestClientBuilder.baseUrl(attBaseUrl).build();
    }

    @Override
    public UUID opCreateUser(String prmUsername, String prmEmail, String prmPassword, enmRole prmRole) {
        String accessToken = opAccessToken();
        String userId;
        try {
            userId = opCreateKeycloakUser(accessToken, prmUsername, prmEmail, prmPassword, true);
        } catch (HttpClientErrorException.Conflict exception) {
            throw new clsUserException(409, "El nombre de usuario ya está registrado en Keycloak");
        }
        opSetApplicationRole(accessToken, userId, prmRole);
        return UUID.fromString(userId);
    }

    @Override
    public UUID opEnsureUser(String prmUsername, String prmEmail, String prmPassword, enmRole prmRole,
                             boolean prmEnabled) {
        String accessToken = opAccessToken();
        Optional<rpsKeycloakUser> existingUser = opFindUser(accessToken, prmUsername);
        if (existingUser.isEmpty()) {
            String userId = opCreateKeycloakUser(accessToken, prmUsername, prmEmail, prmPassword, prmEnabled);
            opSetApplicationRole(accessToken, userId, prmRole);
            return UUID.fromString(userId);
        }

        rpsKeycloakUser user = existingUser.get();
        opUpdateKeycloakUser(accessToken, user, prmEmail, prmEnabled);
        opSetApplicationRole(accessToken, user.id(), prmRole);
        return UUID.fromString(user.id());
    }

    @Override
    public void opUpdateUser(String prmUsername, String prmEmail, String prmPassword, enmRole prmRole,
                             boolean prmEnabled) {
        String accessToken = opAccessToken();
        rpsKeycloakUser user = opRequireUser(accessToken, prmUsername);
        opUpdateKeycloakUser(accessToken, user, prmEmail, prmEnabled);
        if (prmPassword != null && !prmPassword.isBlank()) {
            opResetPassword(accessToken, user.id(), prmPassword);
        }
        opSetApplicationRole(accessToken, user.id(), prmRole);
    }

    @Override
    public void opDeactivateUser(String prmUsername) {
        String accessToken = opAccessToken();
        rpsKeycloakUser user = opRequireUser(accessToken, prmUsername);
        opUpdateKeycloakUser(accessToken, user, user.email(), false);
    }

    private String opAccessToken() {
        if (attClientSecret.isBlank()) {
            throw new IllegalStateException("Configura KEYCLOAK_ADMIN_CLIENT_SECRET para sincronizar usuarios con Keycloak");
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", attClientId);
        form.add("client_secret", attClientSecret);
        rpsToken token = attRestClient.post()
                .uri(attBaseUrl + "/realms/" + attRealm + "/protocol/openid-connect/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(rpsToken.class);
        if (token == null || token.accessToken() == null || token.accessToken().isBlank()) {
            throw new IllegalStateException("Keycloak no devolvió un token para el cliente de administración");
        }
        return token.accessToken();
    }

    private String opCreateKeycloakUser(String prmToken, String prmUsername, String prmEmail, String prmPassword,
                                        boolean prmEnabled) {
        List<rqtKeycloakCredential> credentials = prmPassword == null || prmPassword.isBlank()
                ? List.of() : List.of(new rqtKeycloakCredential("password", prmPassword, false));
        rqtKeycloakUserCreate user = new rqtKeycloakUserCreate(prmUsername, prmEmail, prmEnabled, credentials);
        var response = attRestClient.post()
                .uri(opAdminUri("/users"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + prmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(user)
                .retrieve()
                .toBodilessEntity();
        URI location = response.getHeaders().getLocation();
        if (location == null || location.getPath() == null) {
            throw new IllegalStateException("Keycloak creó el usuario sin devolver su ubicación");
        }
        String path = location.getPath();
        String userId = path.substring(path.lastIndexOf('/') + 1);
        if (userId.isBlank()) throw new IllegalStateException("Keycloak devolvió una ubicación de usuario inválida");
        return userId;
    }

    private Optional<rpsKeycloakUser> opFindUser(String prmToken, String prmUsername) {
        List<rpsKeycloakUser> users = attRestClient.get()
                .uri(uriBuilder -> uriBuilder.path("/admin/realms/{realm}/users")
                        .queryParam("username", prmUsername)
                        .queryParam("exact", true)
                        .build(attRealm))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + prmToken)
                .retrieve()
                .body(new ParameterizedTypeReference<>() { });
        if (users == null) throw new IllegalStateException("Keycloak devolvió una lista de usuarios vacía");
        if (users.size() > 1) {
            throw new IllegalStateException("Keycloak devolvió más de un usuario para el nombre exacto solicitado");
        }
        return users.stream().findFirst();
    }

    private rpsKeycloakUser opRequireUser(String prmToken, String prmUsername) {
        return opFindUser(prmToken, prmUsername)
                .orElseThrow(() -> new clsUserException(404, "El usuario no existe en Keycloak"));
    }

    private void opUpdateKeycloakUser(String prmToken, rpsKeycloakUser prmUser, String prmEmail,
                                      boolean prmEnabled) {
        rqtKeycloakUserUpdate update = new rqtKeycloakUserUpdate(prmUser.username(), prmEmail, prmEnabled);
        attRestClient.put()
                .uri(opAdminUri("/users/" + prmUser.id()))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + prmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(update)
                .retrieve()
                .toBodilessEntity();
    }

    private void opResetPassword(String prmToken, String prmUserId, String prmPassword) {
        rqtKeycloakCredential credential = new rqtKeycloakCredential("password", prmPassword, false);
        attRestClient.put()
                .uri(opAdminUri("/users/" + prmUserId + "/reset-password"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + prmToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(credential)
                .retrieve()
                .toBodilessEntity();
    }

    private void opSetApplicationRole(String prmToken, String prmUserId, enmRole prmRole) {
        List<rpsKeycloakRole> currentRoles = attRestClient.get()
                .uri(opAdminUri("/users/" + prmUserId + "/role-mappings/realm"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + prmToken)
                .retrieve()
                .body(new ParameterizedTypeReference<>() { });
        if (currentRoles == null) throw new IllegalStateException("Keycloak no devolvió los roles del usuario");

        List<rpsKeycloakRole> managedRoles = currentRoles.stream()
                .filter(role -> attApplicationRoles.contains(role.name()))
                .toList();
        rpsKeycloakRole desiredRole = attRestClient.get()
                .uri(opAdminUri("/roles/" + prmRole.name()))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + prmToken)
                .retrieve()
                .body(rpsKeycloakRole.class);
        if (desiredRole == null || desiredRole.id() == null) {
            throw new IllegalStateException("El rol " + prmRole.name() + " no existe en el realm de Keycloak");
        }

        boolean hasDesiredRole = managedRoles.stream().anyMatch(role -> role.name().equals(prmRole.name()));
        if (!hasDesiredRole) {
            attRestClient.post()
                    .uri(opAdminUri("/users/" + prmUserId + "/role-mappings/realm"))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + prmToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(List.of(new rqtKeycloakRole(desiredRole.id(), desiredRole.name())))
                    .retrieve()
                    .toBodilessEntity();
        }

        List<rpsKeycloakRole> obsoleteRoles = managedRoles.stream()
                .filter(role -> !role.name().equals(prmRole.name()))
                .toList();
        if (!obsoleteRoles.isEmpty()) {
            List<rqtKeycloakRole> roleMappings = obsoleteRoles.stream()
                    .map(role -> new rqtKeycloakRole(role.id(), role.name()))
                    .toList();
            attRestClient.method(HttpMethod.DELETE)
                    .uri(opAdminUri("/users/" + prmUserId + "/role-mappings/realm"))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + prmToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(roleMappings)
                    .retrieve()
                    .toBodilessEntity();
        }
    }

    private URI opAdminUri(String prmPath) {
        return UriComponentsBuilder.fromUriString(attBaseUrl)
                .path("/admin/realms/{realm}")
                .path(prmPath)
                .buildAndExpand(attRealm)
                .encode()
                .toUri();
    }

    private record rpsToken(@JsonProperty("access_token") String accessToken) { }

    private record rqtKeycloakCredential(@JsonProperty("type") String type, String value, boolean temporary) { }

    private record rqtKeycloakUserCreate(String username, String email, boolean enabled,
                                         List<rqtKeycloakCredential> credentials) { }

    private record rqtKeycloakUserUpdate(String username, String email, boolean enabled) { }

    private record rqtKeycloakRole(String id, String name) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record rpsKeycloakUser(String id, String username, String email, boolean enabled) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record rpsKeycloakRole(String id, String name) { }
}
