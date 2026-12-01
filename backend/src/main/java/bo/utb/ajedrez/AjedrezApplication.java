package bo.utb.ajedrez;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;

@SpringBootApplication
@org.springframework.scheduling.annotation.EnableScheduling
public class AjedrezApplication extends SpringBootServletInitializer {

    @Override
    protected SpringApplicationBuilder configure(SpringApplicationBuilder builder) {
        return builder.sources(AjedrezApplication.class);
    }

    public static void main(String[] args) {
        SpringApplication.run(AjedrezApplication.class, args);
    }
}
