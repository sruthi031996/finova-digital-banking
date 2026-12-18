package com.finova.banking.event.service;
import com.finova.banking.event.model.BankingTransactionEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.postgresql.PostgreSQLContainer;
import java.util.UUID;
import java.time.Instant;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.*;
@SpringBootTest(properties={"finova.kafka.enabled=false","finova.cache.enabled=false"})
@Testcontainers
class EventPersistenceIntegrationTest {
    @Container @ServiceConnection static PostgreSQLContainer postgres=new PostgreSQLContainer("postgres:17-alpine");
    @Autowired JdbcTemplate jdbc;
    @Autowired NotificationEventService notifications;
    @Autowired AuditEventService audit;
    @Autowired BankingEventParser parser;
    @Autowired tools.jackson.databind.ObjectMapper mapper;
    @Test void duplicateDeliveryCreatesOneRecordPerConsumer() {
        UUID user=UUID.randomUUID(), id=UUID.randomUUID();
        jdbc.update("INSERT INTO users(id,email,password_hash) VALUES (?,?,?)",user,user+"@example.test","test-only");
        var event=new BankingTransactionEvent(id,1,"DEPOSIT_COMPLETED",UUID.randomUUID(),"TXN100000000001",null,UUID.randomUUID(),new BigDecimal("75.00"),"USD",user,Instant.now());
        String payload=mapper.writeValueAsString(event);
        for(int i=0;i<2;i++) { var parsed=parser.parse(payload); notifications.process(parsed); audit.process(parsed,payload); }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE event_id=?",Long.class,id)).isEqualTo(1L);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_events WHERE event_id=?",Long.class,id)).isEqualTo(1L);
    }
    @Test void rejectsMalformedPayload() { assertThatThrownBy(() -> parser.parse("not-json")).isInstanceOf(IllegalArgumentException.class); }
}
