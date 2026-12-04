package co.edu.unicauca.saberpro.user.infrastructure.adapter.out.identity;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import co.edu.unicauca.saberpro.user.domain.model.enmRole;
import java.net.URI;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class clsKeycloakAdminAdapterTest {
    @Test
    void createsKeycloakUserAndAssignsApplicationRole() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        clsKeycloakAdminAdapter adapter = new clsKeycloakAdminAdapter(builder,
                "http://keycloak:8080", "SaberPro", "saberpro-admin", "client-secret");

        server.expect(requestTo("http://keycloak:8080/realms/SaberPro/protocol/openid-connect/token"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"access_token\":\"access-token\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://keycloak:8080/admin/realms/SaberPro/users"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer access-token"))
                .andExpect(jsonPath("$.username").value("ana"))
                .andExpect(jsonPath("$.email").value("ana@example.test"))
                .andExpect(jsonPath("$.credentials[0].value").value("password1"))
                .andRespond(withStatus(HttpStatus.CREATED)
                        .location(URI.create("http://keycloak:8080/admin/realms/SaberPro/users/00000000-0000-0000-0000-000000000001")));
        server.expect(requestTo("http://keycloak:8080/admin/realms/SaberPro/users/00000000-0000-0000-0000-000000000001/role-mappings/realm"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer access-token"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://keycloak:8080/admin/realms/SaberPro/roles/AUTHOR"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"id\":\"author-role-id\",\"name\":\"AUTHOR\"}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://keycloak:8080/admin/realms/SaberPro/users/00000000-0000-0000-0000-000000000001/role-mappings/realm"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$[0].id").value("author-role-id"))
                .andExpect(jsonPath("$[0].name").value("AUTHOR"))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));

        adapter.opCreateUser("ana", "ana@example.test", "password1", enmRole.AUTHOR);

        server.verify();
    }

    @Test
    void ensuresExistingUserWithoutReplacingItsPassword() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        clsKeycloakAdminAdapter adapter = new clsKeycloakAdminAdapter(builder,
                "http://keycloak:8080", "SaberPro", "saberpro-admin", "client-secret");

        server.expect(requestTo("http://keycloak:8080/realms/SaberPro/protocol/openid-connect/token"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"access_token\":\"access-token\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://keycloak:8080/admin/realms/SaberPro/users?username=admin&exact=true"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        "[{\"id\":\"00000000-0000-0000-0000-000000000002\",\"username\":\"admin\",\"email\":\"old@example.test\",\"enabled\":true}]",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://keycloak:8080/admin/realms/SaberPro/users/00000000-0000-0000-0000-000000000002"))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(jsonPath("$.email").value("admin@example.test"))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));
        server.expect(requestTo("http://keycloak:8080/admin/realms/SaberPro/users/00000000-0000-0000-0000-000000000002/role-mappings/realm"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[{\"id\":\"admin-role-id\",\"name\":\"ADMIN\"}]",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://keycloak:8080/admin/realms/SaberPro/roles/ADMIN"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"id\":\"admin-role-id\",\"name\":\"ADMIN\"}",
                        MediaType.APPLICATION_JSON));

        adapter.opEnsureUser("admin", "admin@example.test", "unused-on-existing-user", enmRole.ADMIN, true);

        server.verify();
    }

    @Test
    void updatesUserCredentialsAndReplacesOnlyApplicationRoles() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        clsKeycloakAdminAdapter adapter = new clsKeycloakAdminAdapter(builder,
                "http://keycloak:8080", "SaberPro", "saberpro-admin", "client-secret");

        server.expect(requestTo("http://keycloak:8080/realms/SaberPro/protocol/openid-connect/token"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"access_token\":\"access-token\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://keycloak:8080/admin/realms/SaberPro/users?username=ana&exact=true"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        "[{\"id\":\"00000000-0000-0000-0000-000000000003\",\"username\":\"ana\",\"email\":\"ana@example.test\",\"enabled\":true}]",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://keycloak:8080/admin/realms/SaberPro/users/00000000-0000-0000-0000-000000000003"))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(jsonPath("$.email").value("ana.new@example.test"))
                .andExpect(jsonPath("$.enabled").value(true))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));
        server.expect(requestTo("http://keycloak:8080/admin/realms/SaberPro/users/00000000-0000-0000-0000-000000000003/reset-password"))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(jsonPath("$.value").value("password2"))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));
        server.expect(requestTo("http://keycloak:8080/admin/realms/SaberPro/users/00000000-0000-0000-0000-000000000003/role-mappings/realm"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[{\"id\":\"author-role-id\",\"name\":\"AUTHOR\"}]",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://keycloak:8080/admin/realms/SaberPro/roles/REVIEWER"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"id\":\"reviewer-role-id\",\"name\":\"REVIEWER\"}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://keycloak:8080/admin/realms/SaberPro/users/00000000-0000-0000-0000-000000000003/role-mappings/realm"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$[0].name").value("REVIEWER"))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));
        server.expect(requestTo("http://keycloak:8080/admin/realms/SaberPro/users/00000000-0000-0000-0000-000000000003/role-mappings/realm"))
                .andExpect(method(HttpMethod.DELETE))
                .andExpect(jsonPath("$[0].name").value("AUTHOR"))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));

        adapter.opUpdateUser("ana", "ana.new@example.test", "password2", enmRole.REVIEWER, true);

        server.verify();
    }

    @Test
    void disablesTheMatchingKeycloakAccount() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        clsKeycloakAdminAdapter adapter = new clsKeycloakAdminAdapter(builder,
                "http://keycloak:8080", "SaberPro", "saberpro-admin", "client-secret");

        server.expect(requestTo("http://keycloak:8080/realms/SaberPro/protocol/openid-connect/token"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"access_token\":\"access-token\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://keycloak:8080/admin/realms/SaberPro/users?username=ana&exact=true"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        "[{\"id\":\"00000000-0000-0000-0000-000000000003\",\"username\":\"ana\",\"email\":\"ana@example.test\",\"enabled\":true}]",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://keycloak:8080/admin/realms/SaberPro/users/00000000-0000-0000-0000-000000000003"))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(jsonPath("$.enabled").value(false))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));

        adapter.opDeactivateUser("ana");

        server.verify();
    }
}
