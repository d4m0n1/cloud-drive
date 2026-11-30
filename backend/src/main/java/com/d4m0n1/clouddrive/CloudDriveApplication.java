package com.d4m0n1.clouddrive;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CloudDriveApplication {

	public static void main(String[] args) {
		SpringApplication.run(CloudDriveApplication.class, args);
	}

}
