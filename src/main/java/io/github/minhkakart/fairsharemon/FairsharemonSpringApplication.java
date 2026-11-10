package io.github.minhkakart.fairsharemon;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class FairsharemonSpringApplication {

	public static void main(String[] args) {
		SpringApplication.run(FairsharemonSpringApplication.class, args);
	}

}
