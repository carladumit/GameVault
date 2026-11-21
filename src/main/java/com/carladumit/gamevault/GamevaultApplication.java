package com.carladumit.gamevault;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class GamevaultApplication {

	// ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
	public static void main(String[] args) {
		SpringApplication.run(GamevaultApplication.class, args);
	}
}
