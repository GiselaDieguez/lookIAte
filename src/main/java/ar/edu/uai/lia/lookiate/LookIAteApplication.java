package ar.edu.uai.lia.lookiate;

import ar.edu.uai.lia.lookiateia.client.RestAIClient;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import(RestAIClient.class)
public class LookIAteApplication {

    public static void main(String[] args) {
        SpringApplication.run(LookIAteApplication.class, args);
    }

}
