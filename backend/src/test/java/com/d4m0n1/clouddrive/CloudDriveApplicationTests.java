package com.d4m0n1.clouddrive;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class CloudDriveApplicationTests {

	@Test
	void contextLoads() {
	}

}
