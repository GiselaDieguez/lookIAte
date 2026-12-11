package ar.edu.uai.lia.lookiate;

import org.springframework.boot.SpringApplication;

/**
 * Arranca el backend en la PC con el perfil "local" (H2 en memoria, sin tocar Render).
 * Sirve para probar la app Flutter sin credenciales de la base.
 *
 *   ./mvnw spring-boot:test-run
 *
 * Vive en src/test porque H2 es dependencia de test.
 */
public class LookIAteLocalApplication {

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(LookIAteApplication.class);
        app.setAdditionalProfiles("local");
        app.run(args);
    }
}
