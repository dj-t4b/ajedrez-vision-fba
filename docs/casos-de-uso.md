# Diagrama de casos de uso

GitHub dibuja este diagrama directamente (Mermaid). Los roles de organizador y árbitros son **por torneo**: una misma persona puede tener roles distintos en torneos distintos. El celular de cada mesa no tiene cuenta: se vincula con el QR o el PIN del torneo.

```mermaid
flowchart LR
    admin(["Administrador"])
    org(["Organizador"])
    ap(["Árbitro principal"])
    arb(["Árbitro"])
    cel(["Celular de la mesa<br/>(visión por computadora)"])
    pub(["Público / jurado<br/>(sin cuenta)"])

    subgraph sistema["Sistema de registro de partidas FBA"]
        cu1(["Iniciar sesión en la web"])
        cu2(["Gestionar cuentas de usuario"])
        cu3(["Crear y eliminar torneos"])
        cu4(["Editar datos del torneo"])
        cu5(["Nombrar organizador / árbitro principal"])
        cu6(["Designar árbitros y sus mesas"])
        cu7(["Cargar rondas, partidas y jugadores"])
        cu8(["Abrir vinculación y reasignar mesas"])
        cu9(["Vincular el celular con QR o PIN"])
        cu10(["Ubicar el tablero solo"])
        cu11(["Registrar la jugada más probable"])
        cu12(["Corregir jugadas desde la web"])
        cu13(["Terminar partida"])
        cu14(["Ver partidas en vivo"])
        cu15(["Descargar reportes PDF / Excel"])
        cu16(["Revisar el registro de auditoría"])
        cu17(["Seguir partidas en el visor público"])
        cu18(["Descargar el PGN de una partida"])
    end

    admin --- cu2 & cu3 & cu5 & cu16
    org --- cu1 & cu4 & cu5 & cu14 & cu15
    ap --- cu1 & cu6 & cu7 & cu8 & cu12 & cu13 & cu14 & cu15
    arb --- cu1 & cu12 & cu13 & cu14
    cel --- cu9 & cu10 & cu11 & cu13
    pub --- cu17 & cu18
    cu9 -. include .-> cu10
    cu10 -. include .-> cu11
```

| Caso de uso | Actor | Descripción breve |
|---|---|---|
| Gestionar cuentas | Administrador | Crear, editar, desactivar y eliminar usuarios (rol global ADMIN o USUARIO). |
| Crear y eliminar torneos | Administrador | Solo el administrador; un torneo con partidas no se puede eliminar. |
| Editar datos del torneo | Organizador | Nombre, categoría, ciudad y fecha. Ve todas las partidas, pero no corrige ni finaliza. |
| Nombrar organizador / árbitro principal | Administrador, Organizador | El administrador nombra organizadores; el organizador, al árbitro principal. |
| Designar árbitros y sus mesas | Árbitro principal | Elige árbitros entre los usuarios y a qué mesas atiende cada uno (todas por defecto). |
| Cargar rondas, partidas y jugadores | Árbitro principal | Cada partida va a una mesa; el celular de esa mesa la toma solo. |
| Abrir vinculación y reasignar mesas | Árbitro principal | Un QR + PIN por torneo, válido 15 minutos. Cada celular recibe un código (C-07) y la siguiente mesa libre; el árbitro principal la cambia si hace falta. |
| Vincular el celular | Celular | Escanea el QR o escribe el PIN; no hay inicio de sesión en la app. |
| Ubicar el tablero solo | Celular | En la posición inicial detecta el contorno del tablero, el marco y la orientación. |
| Registrar la jugada más probable | Celular | Cuando la imagen queda quieta, deduce la jugada legal que explica los cambios y la registra con su confianza. Las dudosas se marcan en la web. Usa internet primero y la red local de respaldo; sin ninguna, guarda las jugadas en el celular y las envía en orden al volver la conexión. |
| Corregir jugadas | Árbitro, Árbitro principal | Toca la jugada en la web y arrastra la pieza correcta; las posteriores se descartan y la cámara sigue desde ahí. |
| Terminar partida | Árbitro, Árbitro principal, Celular | Resultado 1-0, 0-1 o ½-½ con confirmación. Mate y ahogado se cierran solos. |
| Descargar reportes | Roles del torneo | Listado del torneo en PDF o Excel. |
| Seguir partidas en el visor público | Público | Página de inicio sin cuenta: galería con todas las mesas del torneo y tablero grande de cada partida, actualizados cada pocos segundos. Botón «Iniciar sesión» para entrar al panel. |
| Descargar el PGN | Público, roles del torneo | Cada partida en formato PGN estándar (lo abren Lichess, ChessBase, etc.). |
| Revisar el registro de auditoría | Administrador | Todo lo que hace cada usuario (admin incluido) y cada celular: quién, qué, cuándo, desde qué IP, con qué datos y si fue rechazado. Filtros y exportación a CSV. Las contraseñas y el PIN no se guardan. El administrador tiene además todos los permisos en cualquier torneo. |
