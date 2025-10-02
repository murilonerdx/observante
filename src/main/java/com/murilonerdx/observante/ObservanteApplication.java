package com.murilonerdx.observante;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class ObservanteApplication {

	public static void main(String[] args) {
		SpringApplication.run(ObservanteApplication.class, args);
	}

}
