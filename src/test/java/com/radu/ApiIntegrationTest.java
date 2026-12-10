package com.radu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.radu.repository.HistoryRepository;
import com.radu.repository.MemberRepository;
import com.radu.repository.SubscriptionRepository;
import com.radu.repository.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "desk", roles = "USER")
class ApiIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired MemberRepository members;
    @Autowired HistoryRepository history;
    @Autowired SubscriptionRepository subscriptions;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwordEncoder;

    @BeforeEach
    void clean() {
        history.deleteAll();
        members.deleteAll();
        subscriptions.deleteAll();
        users.deleteAll();
    }

    // --- helpers ---

    private ResultActions send(String method, String url, String body) throws Exception {
        var req = method.equals("POST") ? post(url) : method.equals("PUT") ? put(url) : delete(url);
        if (body != null) req = req.contentType(MediaType.APPLICATION_JSON).content(body);
        return mvc.perform(req.with(csrf()));
    }

    private long id(ResultActions result) throws Exception {
        JsonNode node = json.readTree(result.andReturn().getResponse().getContentAsString());
        return node.get("id").asLong();
    }

    private long createSubscription() throws Exception {
        return id(send("POST", "/api/subscriptions",
                "{\"subscriptionName\":\"Monthly\",\"length\":30,\"value\":150}").andExpect(status().isCreated()));
    }

    private long createMember(String email) throws Exception {
        return id(send("POST", "/api/members",
                "{\"familyName\":\"Pop\",\"personalName\":\"Ana\",\"email\":\"" + email + "\"}")
                .andExpect(status().isCreated()));
    }

    private ResultActions renew(long memberId, long subId, String start, String end) throws Exception {
        return send("POST", "/api/members/" + memberId + "/renew",
                "{\"idPackage\":" + subId + ",\"dateStart\":\"" + start + "\",\"dateEnd\":\"" + end + "\",\"value\":150}");
    }

    // --- members ---

    @Test
    void memberValidationErrorsAreReadable() throws Exception {
        send("POST", "/api/members", "{\"familyName\":\"\",\"personalName\":\"Ana\",\"email\":\"not-an-email\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("email:")))
                .andExpect(jsonPath("$.message", containsString("familyName:")));
    }

    @Test
    void duplicateMemberEmailIsRejected() throws Exception {
        createMember("ana@example.com");
        send("POST", "/api/members", "{\"familyName\":\"X\",\"personalName\":\"Y\",\"email\":\"ANA@example.com\"}")
                .andExpect(status().isConflict());
    }

    @Test
    void renewSetsCurrentSubscriptionAndEditKeepsIt() throws Exception {
        long sub = createSubscription();
        long member = createMember("ana@example.com");

        renew(member, sub, "2026-01-01", "2026-01-30").andExpect(status().isCreated());

        // Edit without subscription fields, as an older or careless client might send.
        send("PUT", "/api/members/" + member,
                "{\"familyName\":\"Pop\",\"personalName\":\"Ana Maria\",\"email\":\"ana@example.com\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.personalName").value("Ana Maria"))
                .andExpect(jsonPath("$.idSubscription").value(sub))
                .andExpect(jsonPath("$.dateEnd").value("2026-01-30"));

        mvc.perform(get("/api/members/" + member + "/history")).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void invalidRenewalIsRejectedAndChangesNothing() throws Exception {
        long sub = createSubscription();
        long member = createMember("ana@example.com");

        renew(member, sub, "2026-02-01", "2026-01-01")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("dateEnd: must not be before dateStart")));
        renew(member, 9999, "2026-01-01", "2026-01-30")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("idPackage")));

        assertThat(history.count()).isZero();
        assertThat(members.findById(member).orElseThrow().getDateEnd()).isNull();
    }

    @Test
    void deletingMemberDeletesTheirHistory() throws Exception {
        long sub = createSubscription();
        long member = createMember("ana@example.com");
        renew(member, sub, "2026-01-01", "2026-01-30").andExpect(status().isCreated());

        send("DELETE", "/api/members/" + member, null).andExpect(status().isNoContent());
        assertThat(history.count()).isZero();
    }

    // --- subscriptions ---

    @Test
    void subscriptionInUseCannotBeDeleted() throws Exception {
        long sub = createSubscription();
        long member = createMember("ana@example.com");
        renew(member, sub, "2026-01-01", "2026-01-30").andExpect(status().isCreated());

        send("DELETE", "/api/subscriptions/" + sub, null).andExpect(status().isConflict());

        long unused = createSubscription();
        send("DELETE", "/api/subscriptions/" + unused, null).andExpect(status().isNoContent());
    }

    @Test
    void negativeSubscriptionPriceIsRejected() throws Exception {
        send("POST", "/api/subscriptions", "{\"subscriptionName\":\"Bad\",\"value\":-5}")
                .andExpect(status().isBadRequest());
    }

    // --- users ---

    private static final String NEW_USER = "{\"username\":\"maria\",\"personalName\":\"Maria\",\"familyName\":\"Ionescu\","
            + "\"email\":\"maria@example.com\",\"role\":\"USER\",\"password\":\"s3cret-pass\"}";

    @Test
    void nonAdminsCannotManageUsers() throws Exception {
        send("POST", "/api/users", NEW_USER).andExpect(status().isForbidden());
        mvc.perform(get("/api/users")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "boss", roles = "ADMIN")
    void adminCreatesUserWithHashedPasswordThatIsNeverReturned() throws Exception {
        long id = id(send("POST", "/api/users", NEW_USER)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.password").doesNotExist()));

        String stored = users.findById((int) id).orElseThrow().getPassword();
        assertThat(stored).isNotEqualTo("s3cret-pass");
        assertThat(passwordEncoder.matches("s3cret-pass", stored)).isTrue();

        // Blank password on update keeps the old one.
        send("PUT", "/api/users/" + id, NEW_USER.replace("s3cret-pass", "")).andExpect(status().isOk());
        assertThat(users.findById((int) id).orElseThrow().getPassword()).isEqualTo(stored);

        send("POST", "/api/users", NEW_USER).andExpect(status().isConflict());
        send("DELETE", "/api/users/" + id, null).andExpect(status().isNoContent());
    }

    @Test
    @WithAnonymousUser
    void unauthenticatedRequestsGet401() throws Exception {
        mvc.perform(get("/api/members")).andExpect(status().isUnauthorized());
    }
}
