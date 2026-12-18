package dev.osama.auditdemo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class AuditDemoApplication {

	public static void main(String[] args) {
		SpringApplication.run(AuditDemoApplication.class, args);
	}
}
