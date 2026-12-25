package com.eams.eams_chatbot;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
		"spring.mongodb.uri=mongodb://localhost:27017/eams-test",
		"jwt.secret=test-only-secret-that-is-at-least-32-bytes-long",
		"app.seed-admin.enabled=false",
		"app.seed-hr-modules=false"
})
class EamsChatbotApplicationTests {

	@Test
	void contextLoads() {
	}

}
