# Diagrama de despliegue

```mermaid
flowchart LR
    subgraph movil["Celular de cada mesa (Android)"]
        app["App de visión<br/>CameraX + OpenCV + chesslib<br/>cola de jugadas sin conexión"]
    end
    nav["Navegador<br/>(panel y visor público)"]
    subgraph cf["Cloudflare"]
        tunel["Túnel temporal<br/>https://….trycloudflare.com"]
    end
    subgraph pc["PC del torneo · Docker Compose"]
        cfd["cloudflared<br/>(perfil internet)"]
        subgraph wf["WildFly 41"]
            war["ajedrez.war<br/>Spring Boot 3.5 · API /api/v1 · Swagger<br/>+ web React (Vite) en /ajedrez/"]
            ds["Datasource JNDI<br/>java:jboss/datasources/AjedrezDS"]
        end
        db[("MySQL 8.4<br/>Flyway V1–V4")]
    end
    gh["GitHub Actions<br/>backend · web · android · docker"]

    app -- "1º internet (HTTPS)" --> tunel
    nav -- HTTPS --> tunel
    tunel --> cfd --> war
    app -. "2º red local :8080" .-> war
    nav -. "red local :8080" .-> war
    war --> ds --> db
    gh -. "en cada push / PR" .-> war
```

- `iniciar.ps1` abre el puerto 8080 solo en redes privadas y solo mientras dura la demo, levanta los contenedores y muestra la dirección pública del túnel; `detener.ps1` apaga todo y deja el firewall y la red como estaban.
- Las variables de entorno (`.env`: credenciales de MySQL, secreto JWT, dirección del servidor) las lee WildFly; el datasource se crea con `backend/wildfly/datasource.cli` al construir la imagen.
- Los logs salen en JSON (formato ECS) por la consola de WildFly: `docker compose logs wildfly`. El registro de auditoría queda además en la base y se ve en la web (solo administrador).
