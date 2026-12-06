package br.com.devleo.contagora;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ContagoraApplication {

	public static void main(String[] args) {
		SpringApplication.run(ContagoraApplication.class, args);
	}

}
