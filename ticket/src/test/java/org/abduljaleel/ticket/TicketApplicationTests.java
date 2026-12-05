package org.abduljaleel.ticket;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.config.location=classpath:application-test.yaml"
)
@ActiveProfiles("test")
class TicketApplicationTests {

    @Test
    void contextLoads() {
    }
}