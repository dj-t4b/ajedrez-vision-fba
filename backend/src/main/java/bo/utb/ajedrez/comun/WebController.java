package bo.utb.ajedrez.comun;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * La web (React) se sirve desde el mismo .war, en /ajedrez/. Las rutas de la web las resuelve React en el
 * navegador; si alguien entra o recarga directo en una de ellas, el servidor devuelve index.html.
 */
@Controller
public class WebController {

    @GetMapping({"/", "/login", "/panel", "/torneos", "/torneos/{id}", "/partidas", "/partidas/{id}",
            "/usuarios", "/celulares", "/registro", "/vivo", "/vivo/{id}"})
    public String web() {
        return "forward:/index.html";
    }
}
