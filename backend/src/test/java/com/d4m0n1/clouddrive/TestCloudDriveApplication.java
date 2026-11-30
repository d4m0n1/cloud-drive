package com.d4m0n1.clouddrive;

import org.springframework.boot.SpringApplication;

public class TestCloudDriveApplication {

	public static void main(String[] args) {
		SpringApplication.from(CloudDriveApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
