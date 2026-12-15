package org.sid.ebankaiagent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class EbankAiAgentApplication {
	private static final Logger log = LoggerFactory.getLogger(EbankAiAgentApplication.class);

	public static void main(String[] args) {
		SpringApplication.run(EbankAiAgentApplication.class, args);
	}

	// Sans clé OpenAI, l'agent démarre quand même, mais chaque question échoue (erreur 401) :
	// on le signale dès le démarrage
	@Bean
	CommandLineRunner checkOpenAiKey(@Value("${OPENAI_API_KEY:}") String openAiApiKey) {
		return args -> {
			if (openAiApiKey.isBlank()) {
				log.warn("Clé OpenAI absente : la variable d'environnement OPENAI_API_KEY n'est pas définie "
						+ "dans le terminal qui a lancé l'agent. Les questions échoueront (erreur 401).");
			}
		};
	}

}
