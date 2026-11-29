# Sistema de registro de partidas de ajedrez con visión por computadora (FBA)

Proyecto de grado, Ingeniería de Sistemas (UTB).

Un árbitro apunta el teléfono al tablero; la app Android reconoce la jugada en el propio dispositivo y la envía a una API REST. El servidor valida que la jugada sea legal, la guarda y la muestra en vivo en un panel web, donde también se gestionan usuarios por rol y se descargan reportes.

```mermaid
flowchart LR
    A["App Android<br/>CameraX + OpenCV"] -- "POST /api/v1/partidas/{id}/jugadas<br/>JWT" --> B
    W["Panel web<br/>React + Vite"] -- "REST + JWT" --> B
    subgraph Docker Compose
        B["WildFly 41<br/>ajedrez.war (Spring Boot 3)"] -- JDBC --> C[("MySQL 8.4")]
    end
```

| Carpeta | Contenido |
|---|---|
| `backend/` | API REST Spring Boot 3.5 empaquetada como `.war` para WildFly 41. JWT, Swagger/OpenAPI, Flyway, logs SLF4J, reportes PDF (OpenPDF) y Excel (Apache POI). |
| `web/` | React + Vite, servida por WildFly en `/ajedrez/`: visor público (galería y tablero en vivo, sin cuenta) y panel con login, métricas en vivo, partidas con tablero, CRUD de usuarios, equipo por torneo, auditoría y reportes. |
| `android/` | App Kotlin con CameraX y OpenCV. Se compila desde la terminal, sin Android Studio. |
| `docs/` | UML: [casos de uso](docs/casos-de-uso.md), [clases](docs/clases.md), [entidad-relación](docs/er.md), [despliegue](docs/despliegue.md). |
| `tasks/` | Plan y tareas por sprint. |

## Capturas

| App Android: tablero detectado solo | Panel web: partida registrada por la cámara |
|---|---|
| <img src="docs/capturas/app-01-camara.png" width="260"> | <img src="docs/capturas/web-04-partida-tablero.png" width="520"> |

Más capturas y reportes de ejemplo (PDF y Excel) en [`docs/capturas`](docs/capturas).

## Cómo se reconoce la jugada

En lugar de clasificar cada pieza (lento y frágil), la app compara fotos y razona con las reglas del ajedrez. Funciona con un tablero estándar cualquiera, sin marcadores, y con el celular inclinado (no hace falta ponerlo encima del tablero).

1. **Ubica el tablero solo**, en la posición inicial:
   - busca el contorno exterior del tablero (el cuadrilátero convexo más grande) y lo endereza con una homografía;
   - dentro, encuentra el ancho del marco a cada lado buscando dónde 9 líneas igualmente espaciadas calzan con los bordes de las casillas;
   - decide la orientación con las piezas: las blancas están del lado de las piezas claras y la columna «a» sale del color de las casillas (a1 es oscura).
2. **Fija enfoque y exposición** de la cámara para que no cambien entre fotos.
3. Después de cada jugada **compara cada casilla con la foto anterior**. Solo mide el centro de la casilla, corrido hacia la cámara, que es donde apoya la base de la pieza: con la cámara inclinada las piezas se recuestan y tapan los bordes de las casillas vecinas.
4. **Elige entre las jugadas legales** la que mejor explica los cambios (incluye enroque, captura al paso y coronación). La confianza se mide comparando la ventaja de la mejor jugada con el ruido de la cámara; si es baja, muestra las opciones en notación algebraica para que el árbitro elija.
5. Envía la jugada en notación UCI (`e2e4`) con su confianza. El servidor la vuelve a validar con las reglas.

La app usa primero la dirección de internet (túnel) y, si no responde, la de la red local. Si no responde ninguna, guarda las jugadas en el celular y las envía en orden cuando vuelve la conexión.

Si la cámara se equivoca, el árbitro deshace la última jugada o la carga a mano. Si la detección automática falla, se calibra tocando las 4 esquinas.

En la prueba con un tablero plegable real, la app registró sola una partida de 37 jugadas (enroques, capturas y una captura al paso incluidas) sin correcciones.

## Demo con un clic (iniciar.ps1 / detener.ps1)

Para la defensa o para probar con varios celulares, en la raíz del repositorio:

```powershell
powershell -ExecutionPolicy Bypass -File iniciar.ps1
```

`iniciar.ps1` pide permisos de administrador y:

1. enciende Docker Desktop si hace falta;
2. guarda cómo estaba cada red y marca como **privada** la red Wi-Fi mientras dure la demo;
3. abre el puerto **8080 solo para redes privadas** (regla de firewall temporal);
4. pone la IP del PC en `.env` (`SERVIDOR_PUBLICO`, la dirección local de respaldo de los celulares);
5. levanta WildFly + MySQL y un **túnel de Cloudflare** con una dirección pública temporal `https://….trycloudflare.com` (gratis, sin cuenta, cambia cada vez), para que el jurado entre desde su propio celular o laptop;
6. muestra las direcciones y abre el panel.

Con `-SinInternet` no levanta el túnel (solo red local). Al terminar:

```powershell
powershell -ExecutionPolicy Bypass -File detener.ps1
```

`detener.ps1` apaga los contenedores (los datos de MySQL se conservan), **borra la regla del firewall** y devuelve cada red a la categoría que tenía. Antes de abrir el túnel, cambie la contraseña del administrador: la dirección es pública mientras está activa.

## Ejecutar con Docker Compose

Requisitos: Docker Desktop.

```powershell
copy .env.example .env
docker compose up --build
```

- API: http://localhost:8080/ajedrez/api/v1/health
- Swagger UI: http://localhost:8080/ajedrez/swagger-ui.html
- MySQL queda expuesto en el puerto 3307 del equipo.

Al arrancar con la base vacía se crea el administrador definido en `.env` (`ADMIN_EMAIL` / `ADMIN_PASSWORD`).

**WildFly 41:** al construir la imagen se registra en WildFly el driver de MySQL y el **datasource JNDI** `java:jboss/datasources/AjedrezDS` (`backend/wildfly/datasource.cli`); la URL, el usuario y la clave se leen de las variables de entorno al arrancar, y la aplicación usa ese datasource (`SPRING_DATASOURCE_JNDI_NAME`).

**Logs:** la aplicación escribe **logs estructurados en JSON** (formato ECS: fecha, nivel, clase, hilo y mensaje), visibles con `docker compose logs -f wildfly`. Además, cada acción de los usuarios y los celulares queda en el **registro de auditoría** (pantalla «Registro» del administrador).

## Ejecutar sin Docker (desarrollo)

Requisitos: JDK 21 o superior, Maven, Node 20+, un MySQL o MariaDB local y WildFly 41.

```powershell
cd backend
mvn package
copy target\ajedrez.war C:\wildfly\standalone\deployments\
```

Las credenciales de la base se pasan con variables de entorno antes de iniciar WildFly (`DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`).

Panel web:

```powershell
cd web
npm install
npm run dev
```

Abrir http://localhost:5173. Vite reenvía `/ajedrez` al WildFly local.

## App Android (sin Android Studio)

Requisitos: JDK 17 o superior y las herramientas de línea de comandos del SDK de Android con las licencias aceptadas (`sdkmanager --licenses`). Crear `android/local.properties` con la ruta del SDK, por ejemplo `sdk.dir=C\:/Users/USUARIO/Android/Sdk`.

```powershell
cd android
.\gradlew.bat testDebugUnitTest assembleDebug
```

Con el celular conectado por USB y la depuración USB activada:

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

El APK ya compilado está en la sección **Releases** del repositorio.

**Uso:** el administrador crea el torneo y nombra al organizador; el organizador nombra al árbitro principal (y a su adjunto, que lo reemplaza en su ausencia); el árbitro principal designa árbitros, carga las partidas por mesa con los jugadores y abre la **vinculación de celulares** en la pestaña Celulares. Cuando la ronda está lista, toca **Iniciar ronda** y todos los celulares empiezan a leer a la vez. Cada celular escanea el QR (o escribe el PIN): recibe un código (C-07) y una mesa, que muestra arriba en grande. Con el tablero en la posición inicial y el celular fijo en un soporte (puede estar inclinado), la cuadrícula verde aparece sola.

**Registro automático:** no hace falta tocar nada. Registra siempre la jugada más probable; si la confianza es baja la muestra en ámbar con «?» y queda marcada en la web para que el árbitro la revise. La app compara unas 3 imágenes por segundo; cuando hubo movimiento (la mano del jugador) y la imagen vuelve a quedar quieta ~1 segundo, deduce la jugada y la registra. La jugada aparece grande y en verde en el centro de la pantalla un momento, **sin sonido** para no distraer a los jugadores. Si la mano pasó sin mover nada, no hace nada.
- «Terminar partida»: elegir 1-0, 0-1 o ½-½ y confirmar.
- «Deshacer»: quita la última jugada. Las demás correcciones se hacen desde la web, tocando la jugada (las dudosas aparecen marcadas).
- Toque en «Calibrar»: calibración manual (esquinas a8, h8, h1, a1). Pulsación larga en «Calibrar»: vuelve a buscar el tablero solo.

### Conectar el celular con el servidor

**Por cable USB (lo más simple):** con la depuración USB activada, `adb reverse tcp:8080 tcp:8080` y en la app el servidor es `http://localhost:8080/ajedrez`.

**Por Wi-Fi (varios celulares, sin cable):**
1. Celulares y PC en la **misma red Wi-Fi** (sirve el punto de acceso de un celular).
2. Ver la IP del PC en esa red con `ipconfig` (la del adaptador «Wi-Fi», por ejemplo `192.168.100.145`) y ponerla en `.env`: `SERVIDOR_PUBLICO=http://192.168.100.145:8080/ajedrez`, luego `docker compose up -d`. Esa dirección es la que lleva el QR de vinculación (también se puede cambiar en la web, en la pestaña Celulares).
3. Una sola vez, en PowerShell **como administrador**: marcar la red como privada y abrir el puerto 8080 solo para redes privadas.
   ```powershell
   Set-NetConnectionProfile -InterfaceAlias "Wi-Fi" -NetworkCategory Private
   New-NetFirewallRule -DisplayName "Ajedrez API 8080" -Direction Inbound -Protocol TCP -LocalPort 8080 -Action Allow -Profile Private
   ```
4. Para comprobarlo, abrir `http://IP-DEL-PC:8080/ajedrez/api/v1/health` en el navegador del celular: debe decir `{"estado":"ok"}`. Después, escanear el QR de la web con la app.

En redes públicas o de la universidad (que suelen aislar a los equipos entre sí) conviene usar el punto de acceso de un celular.

## Pruebas

```powershell
cd backend
mvn test
```

`FlujoApiTest` recorre el flujo completo contra una base H2 en memoria: login, permisos por rol, creación de partida, jugadas legales e ilegales, mate y cierre automático, deshacer, panel, reportes, auditoría, visor público y PGN. La app tiene 24 pruebas unitarias (`android/gradlew testDebugUnitTest`).

**CI:** GitHub Actions ([`.github/workflows/ci.yml`](.github/workflows/ci.yml)) compila y prueba backend, web y app, y construye la imagen Docker en cada push y pull request.

## API principal

| Método | Ruta | Rol |
|---|---|---|
| POST | `/api/v1/auth/login` | público |
| GET | `/api/v1/torneos`, `/api/v1/torneos/{id}` | cualquiera autenticado |
| POST/DELETE | `/api/v1/torneos` | ADMIN |
| PUT | `/api/v1/torneos/{id}` | ADMIN, organizador |
| GET/POST | `/api/v1/torneos/{id}/asignaciones` (equipo) · PUT `/api/v1/asignaciones/{id}/mesas` · DELETE | según el rol (ver matriz) |
| POST/DELETE | `/api/v1/torneos/{id}/vinculacion` (QR + PIN) | ADMIN, árbitro principal |
| GET | `/api/v1/dispositivos` · `/api/v1/torneos/{id}/dispositivos` · PUT `/api/v1/dispositivos/{id}/mesa` (mesa y torneo) · DELETE | roles del torneo / árbitro principal y adjunto |
| GET | `/api/v1/partidas?torneoId=&estado=`, `/api/v1/partidas/{id}` | cualquiera autenticado |
| POST | `/api/v1/partidas` (mesa, ronda, jugadores) · POST `/iniciar?torneoId=&ronda=` · POST `/{id}/reabrir` · DELETE | ADMIN, árbitro principal y adjunto |
| POST | `/api/v1/partidas/{id}/jugadas` · `/{id}/jugadas/{n}/corregir` · DELETE `/ultima` · PATCH `/resultado` | ADMIN, árbitro principal, árbitro de esa mesa |
| GET/POST/PUT/DELETE | `/api/v1/usuarios` · GET `/api/v1/usuarios/directorio` | ADMIN · cualquiera autenticado |
| GET | `/api/v1/auditoria?texto=&tipo=&desde=&hasta=` · `/api/v1/auditoria/csv` | ADMIN |
| GET | `/api/v1/dashboard` | cualquiera autenticado |
| GET | `/api/v1/reportes/partidas.pdf?torneoId=`, `.xlsx` | roles del torneo (sin torneo: ADMIN) |
| GET | `/api/v1/publico/torneos` · `/torneos/{id}/partidas` · `/partidas/{id}` · `/partidas/{id}/pgn` | público (solo lectura) |
| POST | `/api/v1/dispositivo/vincular` · GET `/estado` · POST `/jugadas` · DELETE `/jugadas/ultima` · POST `/resultado` | el celular, con su token (cabecera `X-Dispositivo`) |

La documentación completa está en Swagger UI.
