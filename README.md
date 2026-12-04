# Saber Pro — Instalación rápida

## Requisitos

- **Docker** con Docker Compose v2 (la compilación se hace dentro de Docker; no necesitas instalar Java ni Maven).
- Un contenedor de **Keycloak** llamado `keycloak`, publicado en `http://localhost:8080`. `docker compose` no lo inicia.

## Instalación

**1. Keycloak.** En la consola de administración (`http://localhost:8080`) crea el realm `SaberPro` con **Create realm → Browse** e importa [`infra/keycloak/realm-saberpro.json`](./infra/keycloak/realm-saberpro.json) (si el realm ya existe, omite la importación). Luego, en el cliente `saberpro-admin`:

- **Service accounts roles → Assign role**: del cliente `realm-management` asigna `manage-users`, `view-users`, `query-users` y `view-realm`.
- **Credentials**: copia el *Client secret*.

**2. Archivo `.env`.** En la raíz del proyecto:

```bash
cp .env.example .env          # Linux / macOS
Copy-Item .env.example .env   # Windows (PowerShell)
```

Edita `.env` y cambia los valores `replace-...`: `KEYCLOAK_ADMIN_CLIENT_SECRET` (el secreto del paso 1), los datos del primer administrador (`SABERPRO_ADMIN_*`, contraseña de 8 caracteres o más), las contraseñas de las bases de datos y de RabbitMQ, y los datos del servidor de correo (`SMTP_*`, `EMAIL_FROM`).

**3. Base de datos y RabbitMQ** (esto crea la red `saberpro-net`):

```bash
docker compose up -d postgres rabbitmq
```

**4. Conectar Keycloak a la red** (si ya está conectado, omite este paso):

```bash
docker network connect --alias keycloak saberpro-net keycloak
```

**5. Microservicios** (la primera vez tarda varios minutos):

```bash
docker compose up --build -d
```

**6. Interfaz web:**

```powershell
.\ui\serve.cmd                                     # Windows
```
```bash
python3 -m http.server 5500 --directory ui        # Linux / macOS
```

**7. Abrir** [http://localhost:5500](http://localhost:5500) e iniciar sesión con un usuario activo de Keycloak que tenga alguno de los roles `ADMIN`, `AUTHOR`, `REVIEWER`, `STUDENT` o `TEACHER` (por ejemplo, el administrador definido en `.env`).

Verificación opcional: `curl http://localhost:8081/actuator/health` debe responder `{"status":"UP"}`.

---

## Puertos y dónde modificarlos

| Servicio | Puerto | Dónde se cambia |
|---|---|---|
| Keycloak | **8080** | Ver [Keycloak](#keycloak-8080) |
| API Gateway | **8081** | Ver [API Gateway](#api-gateway-8081) |
| Interfaz web | **5500** | Ver [Interfaz web](#interfaz-web-5500) |
| Consola de RabbitMQ | **15672** | `.env` → `RABBITMQ_UI_PORT` |

Los microservicios, PostgreSQL y RabbitMQ (AMQP) no se publican en tu máquina; solo se comunican dentro de la red de Docker y no es necesario tocar sus puertos.

Después de cambiar un valor de `.env`, aplica con `docker compose up -d`.

### API Gateway (8081)

1. `.env` → `GATEWAY_PORT=<nuevo puerto>`.
2. `ui/index.html` → `<meta name="api-base-url" content="http://localhost:<nuevo puerto>">`.

### Interfaz web (5500)

1. `ui/serve.ps1` → línea `$listener.Prefixes.Add('http://localhost:5500/')` (en Linux/macOS, el número en el comando `python3 -m http.server`).
2. `.env` → `UI_ALLOWED_ORIGIN=http://localhost:<nuevo puerto>`.
3. Keycloak → cliente `security` → **Valid redirect URIs** (`http://localhost:<nuevo puerto>/*`) y **Web origins** (`http://localhost:<nuevo puerto>`).

### Keycloak (8080)

1. Cambia el puerto publicado donde creaste el contenedor de Keycloak (opción `-p <nuevo>:8080`).
2. `.env` → `KEYCLOAK_ISSUER=http://localhost:<nuevo puerto>/realms/SaberPro`.
3. Las demás variables `KEYCLOAK_*` apuntan a `http://keycloak:8080` (dirección interna de Docker) y no cambian mientras Keycloak siga escuchando en 8080 dentro de su contenedor.
