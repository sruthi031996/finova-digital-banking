package com.finova.banking.security.integration;

import com.finova.banking.security.entity.User;
import com.finova.banking.security.entity.RoleName;
import com.finova.banking.security.repository.UserRepository;
import com.finova.banking.security.repository.RoleRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class SecurityIntegrationTest {
    @Container @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired PasswordEncoder encoder;
    static final String AUTH = "/api/v1/auth";
    static final String CUSTOMERS = "/api/v1/customers";
    static final String ACCOUNTS = "/api/v1/accounts";
    static final String TX = "/api/v1/transactions";
    static final String PASSWORD = "IntegrationOnly@2026";
    static final String NEW_PASSWORD = "IntegrationChanged@2026";
    record Session(String email, String access, String refresh, String customerId) {}
    record Fixture(Session alice, Session bob, Session banker, String a, String b, String savings) {}

    private ResultActions postJson(String path, Map<String, ?> body, String token) throws Exception {
        var request = post(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        if (token != null) request.header("Authorization", "Bearer " + token);
        return mvc.perform(request);
    }
    private ResultActions getAuth(String path, String token) throws Exception {
        var request = get(path);
        if (token != null) request.header("Authorization", "Bearer " + token);
        return mvc.perform(request);
    }
    private String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString();
    }
    private String field(String response, String path) { return JsonPath.read(response, path); }
    private Session session(String email, String response) {
        return new Session(email, field(response,"$.data.accessToken"), field(response,"$.data.refreshToken"), field(response,"$.data.user.customerId"));
    }
    private Session register() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        String response = body(postJson(AUTH+"/register", Map.of("firstName","Test", "lastName","Customer", "email",email,"phoneNumber","+15550101234","dateOfBirth","1995-05-15","password",PASSWORD),null)
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.user.roles[0]").value("CUSTOMER")));
        return session(email,response);
    }
    private Session login(String email, String password) throws Exception {
        return session(email,body(postJson(AUTH+"/login",Map.of("email",email,"password",password),null).andExpect(status().isOk())));
    }
    private Session staff(RoleName role) throws Exception {
        User user = new User();
        user.setEmail(UUID.randomUUID()+"@example.com");
        user.setPasswordHash(encoder.encode(PASSWORD));
        user.addRole(roles.findByName(role).orElseThrow());
        users.saveAndFlush(user);
        return login(user.getEmail(),PASSWORD);
    }
    private String account(Session banker, Session customer, String type) throws Exception {
        return field(body(postJson(ACCOUNTS,Map.of("customerId",customer.customerId(),"accountType",type),banker.access()).andExpect(status().isCreated())),"$.data.id");
    }
    private Fixture fixture() throws Exception {
        Session alice=register(), bob=register(), banker=staff(RoleName.BANKER);
        return new Fixture(alice,bob,banker,account(banker,alice,"CHECKING"),account(banker,bob,"CHECKING"),account(banker,alice,"SAVINGS"));
    }
    private ResultActions money(String operation, Session user, UUID key, Map<String,?> payload) throws Exception {
        return mvc.perform(post(TX+"/"+operation).header("Authorization","Bearer "+user.access()).header("Idempotency-Key",key.toString()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(payload)));
    }
    private Map<String,?> amount(String account, int value) { return Map.of("accountId",account,"amount",value); }
    private Map<String,?> transfer(String source,String destination,int value) { return Map.of("sourceAccountId",source,"destinationAccountId",destination,"amount",value); }
    private void balance(Session user,String account,int expected) throws Exception {
        String response=body(getAuth(ACCOUNTS+"/"+account+"/balance",user.access()).andExpect(status().isOk()));
        Number actual=JsonPath.read(response,"$.data.balance");
        assertThat(new BigDecimal(actual.toString())).isEqualByComparingTo(BigDecimal.valueOf(expected));
    }
    private ResultActions refresh(String token) throws Exception { return postJson(AUTH+"/refresh",Map.of("refreshToken",token),null); }

    @Test void registrationAndLoginIssueUsableJwt() throws Exception {
        Session a=register(), logged=login(a.email(),PASSWORD);
        assertThat(logged.access()).isNotEqualTo(a.access());
        getAuth(AUTH+"/me",logged.access()).andExpect(status().isOk()).andExpect(jsonPath("$.data.email").value(a.email()));
        postJson(AUTH+"/login",Map.of("email",a.email(),"password","IncorrectPassword@2026"),null).andExpect(status().isUnauthorized());
    }
    @Test void missingInvalidAndTamperedJwtAreRejected() throws Exception {
        Session a=register();
        getAuth(AUTH+"/me",null).andExpect(status().isUnauthorized());
        getAuth(AUTH+"/me","invalid-token").andExpect(status().isUnauthorized());
        String token=a.access(); int signature=token.lastIndexOf('.')+1;
        String tampered=token.substring(0,signature)+(token.charAt(signature)=='A'?'B':'A')+token.substring(signature+1);
        getAuth(AUTH+"/me",tampered).andExpect(status().isUnauthorized());
        getAuth(AUTH+"/me",a.refresh()).andExpect(status().isUnauthorized());
    }
    @Test void customerAndAccountReadsAreIsolated() throws Exception {
        Fixture f=fixture();
        getAuth(CUSTOMERS+"/"+f.alice.customerId(),f.alice.access()).andExpect(status().isOk());
        getAuth(CUSTOMERS+"/"+f.bob.customerId(),f.alice.access()).andExpect(status().isForbidden());
        getAuth(ACCOUNTS+"/"+f.a,f.alice.access()).andExpect(status().isOk());
        String response=body(getAuth(ACCOUNTS+"/"+f.b,f.bob.access()).andExpect(status().isOk()));
        String number=field(response,"$.data.accountNumber");
        getAuth(ACCOUNTS+"/number/"+number,f.alice.access()).andExpect(status().isForbidden());
        getAuth(ACCOUNTS+"/"+f.b,f.alice.access()).andExpect(status().isForbidden());
        getAuth(ACCOUNTS+"/"+f.b+"/balance",f.alice.access()).andExpect(status().isForbidden());
        getAuth(ACCOUNTS+"/customer/"+f.bob.customerId(),f.alice.access()).andExpect(status().isForbidden());
        getAuth(TX+"/account/"+f.b,f.alice.access()).andExpect(status().isForbidden());
        getAuth(TX+"/account/"+f.b+"/statement?startDate=2026-01-01T00:00:00Z&endDate=2026-02-01T00:00:00Z",f.alice.access()).andExpect(status().isForbidden());
    }
    @Test void authorizedFinancialOperationsUpdateBalances() throws Exception {
        Fixture f=fixture();
        money("deposit",f.alice,UUID.randomUUID(),amount(f.a,100)).andExpect(status().isCreated());
        money("withdraw",f.alice,UUID.randomUUID(),amount(f.a,20)).andExpect(status().isCreated());
        money("transfer",f.alice,UUID.randomUUID(),transfer(f.a,f.savings,30)).andExpect(status().isCreated());
        balance(f.alice,f.a,50); balance(f.alice,f.savings,30);
        getAuth(TX+"/account/"+f.a,f.alice.access()).andExpect(status().isOk());
    }
    @Test void forbiddenFinancialOperationsDoNotChangeBalances() throws Exception {
        Fixture f=fixture();
        money("deposit",f.alice,UUID.randomUUID(),amount(f.a,100)).andExpect(status().isCreated());
        money("deposit",f.bob,UUID.randomUUID(),amount(f.b,80)).andExpect(status().isCreated());
        money("deposit",f.alice,UUID.randomUUID(),amount(f.b,10)).andExpect(status().isForbidden());
        money("withdraw",f.alice,UUID.randomUUID(),amount(f.b,10)).andExpect(status().isForbidden());
        money("transfer",f.alice,UUID.randomUUID(),transfer(f.a,f.b,10)).andExpect(status().isForbidden());
        money("transfer",f.alice,UUID.randomUUID(),transfer(f.b,f.a,10)).andExpect(status().isForbidden());
        balance(f.alice,f.a,100); balance(f.bob,f.b,80);
    }
    @Test void staffCanReadButCannotMoveCustomerFunds() throws Exception {
        Fixture f=fixture(); Session admin=staff(RoleName.ADMIN);
        getAuth(CUSTOMERS,f.alice.access()).andExpect(status().isForbidden());
        getAuth(ACCOUNTS,f.alice.access()).andExpect(status().isForbidden());
        postJson(ACCOUNTS,Map.of("customerId",f.alice.customerId(),"accountType","CHECKING"),f.alice.access()).andExpect(status().isForbidden());
        for(Session staff: new Session[]{f.banker,admin}) {
            getAuth(CUSTOMERS+"/"+f.alice.customerId(),staff.access()).andExpect(status().isOk());
            getAuth(ACCOUNTS+"/"+f.a,staff.access()).andExpect(status().isOk());
            money("deposit",staff,UUID.randomUUID(),amount(f.a,10)).andExpect(status().isForbidden());
            money("withdraw",staff,UUID.randomUUID(),amount(f.a,10)).andExpect(status().isForbidden());
            money("transfer",staff,UUID.randomUUID(),transfer(f.a,f.savings,10)).andExpect(status().isForbidden());
        }
        balance(f.alice,f.a,0);
    }
    @Test void idempotencyIsScopedToUserAndCannotBypassOwnership() throws Exception {
        Fixture f=fixture(); UUID key=UUID.randomUUID();
        String first=body(money("deposit",f.alice,key,amount(f.a,100)).andExpect(status().isCreated()));
        String replay=body(money("deposit",f.alice,key,amount(f.a,100)).andExpect(status().isCreated()));
        assertThat(field(replay,"$.data.id")).isEqualTo(field(first,"$.data.id"));
        money("deposit",f.alice,key,amount(f.a,101)).andExpect(status().isConflict());
        money("deposit",f.bob,key,amount(f.a,100)).andExpect(status().isForbidden());
        String other=body(money("deposit",f.bob,key,amount(f.b,100)).andExpect(status().isCreated()));
        assertThat(field(other,"$.data.id")).isNotEqualTo(field(first,"$.data.id"));
        balance(f.alice,f.a,100); balance(f.bob,f.b,100);
    }
    @Test void refreshRotationAndReuseRevokeOnlyTheAffectedFamily() throws Exception {
        Session a=register(), independent=login(a.email(),PASSWORD);
        Session rotated=session(a.email(),body(refresh(a.refresh()).andExpect(status().isOk())));
        assertThat(rotated.refresh()).isNotEqualTo(a.refresh());
        getAuth(AUTH+"/me",rotated.access()).andExpect(status().isOk());
        refresh(a.refresh()).andExpect(status().isUnauthorized());
        refresh(rotated.refresh()).andExpect(status().isUnauthorized());
        refresh(independent.refresh()).andExpect(status().isOk());
    }
    @Test void logoutRevokesRefreshFamilyAndRejectsOtherUsersToken() throws Exception {
        Session a=register(), b=register();
        postJson(AUTH+"/logout",Map.of("refreshToken",b.refresh()),a.access()).andExpect(status().isUnauthorized());
        postJson(AUTH+"/logout",Map.of("refreshToken",a.refresh()),a.access()).andExpect(status().isOk());
        refresh(a.refresh()).andExpect(status().isUnauthorized());
        refresh(b.refresh()).andExpect(status().isOk());
    }
    @Test void passwordChangeRevokesAllRefreshSessions() throws Exception {
        Session a=register(), b=login(a.email(),PASSWORD);
        postJson(AUTH+"/change-password",Map.of("currentPassword",PASSWORD,"newPassword",NEW_PASSWORD),a.access()).andExpect(status().isOk());
        refresh(a.refresh()).andExpect(status().isUnauthorized());
        refresh(b.refresh()).andExpect(status().isUnauthorized());
        postJson(AUTH+"/login",Map.of("email",a.email(),"password",PASSWORD),null).andExpect(status().isUnauthorized());
        Session changed=login(a.email(),NEW_PASSWORD);
        getAuth(AUTH+"/me",changed.access()).andExpect(status().isOk());
    }
}
