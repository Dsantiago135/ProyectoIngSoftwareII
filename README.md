# Saber Pro - Versión II

## Descripción
Esta segunda versión de **Saber Pro** presenta un cambio en su arquitectura, pasando de un enfoque monolítico a una arquitectura basada en **microservicios**.

Cada microservicio está diseñado con un modelo hexagonal permitiendo un encapsulamiento de la lógica de negocio y los adaptadores, haciendo que las modificaciones entre peticiones REST o conexiones a terceros sean más fáciles de modificar

## Diagrama de arquitectura C4
Los modelos C4 están disponibles en su versión png y .puml para su extracción y manipulación.

[**Ver arquitectura C4 - Versión II**]()

[**Documento**](https://docs.google.com/document/d/1AmxTNa1eKVW7fapF0oKqBbLF0SnMsPxm/edit?usp=sharing&ouid=101853165330918560541&rtpof=true&sd=true)

## Ejecución local con Keycloak

La aplicación usa el contenedor Keycloak existente en `http://localhost:8080`; `docker compose` no inicia ni reemplaza Keycloak. El realm `SaberPro` ya responde en el contenedor actual. En la consola de administración, verifica que tenga los clientes y roles indicados abajo. Si el realm no existe en otra instalación, impórtalo desde [realm-saberpro.json](./infra/keycloak/realm-saberpro.json).

1. Verifica que el cliente `security` sea público, tenga **Direct access grants** activado y use `http://localhost:5500` como origen web. Asegúrate de que existan los roles de realm `ADMIN`, `AUTHOR`, `REVIEWER`, `STUDENT` y `TEACHER`.
2. Verifica que exista el cliente confidencial `saberpro-admin` con **Service accounts** activado. Si falta, crea un cliente OpenID Connect, activa **Client authentication** y **Service accounts roles**, y desactiva los flujos de navegador y acceso directo. En **Service account roles**, asigna del cliente `realm-management` los roles `manage-users`, `view-users`, `query-users` y `view-realm`. Copia el secreto de **Credentials**.
3. En la raíz del proyecto, crea `.env` desde `.env.example`. Reemplaza `KEYCLOAK_ADMIN_CLIENT_SECRET` por el secreto anterior y define contraseñas propias para `SABERPRO_ADMIN_PASSWORD` y las bases de datos.
4. `SABERPRO_ADMIN_USERNAME`, `SABERPRO_ADMIN_PASSWORD` y `SABERPRO_ADMIN_EMAIL` crean el primer administrador tanto en Keycloak como en MCUser. Si ya hay un usuario administrador en el realm, la semilla lo conserva y sincroniza su correo/rol sin cambiar su contraseña.
5. Inicia primero la base de datos y RabbitMQ para crear la red Docker de la aplicación:

   ```powershell
   docker compose up -d postgres rabbitmq
   ```

6. Conecta el contenedor Keycloak existente a esa red antes de iniciar MCUser:

   ```powershell
   docker network connect --alias keycloak saberpro-net keycloak
   ```

   Si ya está conectado a `saberpro-net`, no repitas este paso.
7. Inicia los microservicios:

   ```powershell
   docker compose up --build -d
   ```

8. Sirve la interfaz en otra terminal de PowerShell. Usa el iniciador, que permite ejecutar el servidor aunque la política local bloquee scripts:

   ```powershell
   .\ui\serve.cmd
   ```

9. Abre [http://localhost:5500](http://localhost:5500) e inicia sesión con el nombre de usuario y contraseña de una cuenta activa de Keycloak que tenga asignado al menos uno de los roles de aplicación (`ADMIN`, `AUTHOR`, `REVIEWER`, `STUDENT` o `TEACHER`). No es necesario que la cuenta sea la semilla `SABERPRO_ADMIN` de `.env`. El Gateway queda disponible en `http://localhost:8081`.

El Gateway valida el emisor `http://localhost:8080/realms/SaberPro` y obtiene las claves desde `http://keycloak:8080` dentro de la red Docker. Si cambias el nombre del realm o la red, actualiza `KEYCLOAK_ISSUER` y `KEYCLOAK_JWKS_URI` en `.env`.

El cliente `security` usa el flujo de credenciales directas para este inicio de sesión local. La UI envía la solicitud de token al Gateway, que la reenvía a Keycloak para evitar depender de CORS configurado en el cliente público. El panel **Usuarios** sincroniza alta, correo, rol, contraseña y desactivación entre MCUser y Keycloak; las contraseñas de usuarios existentes no se reemplazan durante el arranque.

## Informe de reparación

Consulta [INFORME-REPARACION.md](./INFORME-REPARACION.md) para el diagnóstico de los fallos, sus causas, los cambios realizados y las comprobaciones ejecutadas.