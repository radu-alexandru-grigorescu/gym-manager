package com.radu.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;

import com.radu.assistant.model.ToolCall;
import com.radu.model.History;
import com.radu.model.Member;
import com.radu.model.Subscription;
import com.radu.repository.HistoryRepository;
import com.radu.repository.MemberRepository;
import com.radu.repository.SubscriptionRepository;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@ActiveProfiles("test")
class GymToolsTest {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 11);

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(TODAY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        }
    }

    @Autowired GymTools tools;
    @Autowired ObjectMapper json;
    @Autowired MemberRepository members;
    @Autowired SubscriptionRepository subscriptions;
    @Autowired HistoryRepository history;

    long monthly;
    long yearly;
    long ana;
    long stefan;

    @BeforeEach
    void seed() {
        history.deleteAll();
        members.deleteAll();
        subscriptions.deleteAll();

        monthly = subscription("Monthly", 150, 30);
        yearly = subscription("Yearly", 1200, 365);

        ana = member("Pop", "Ana", "ana@example.com", "0722 111 222", monthly, TODAY.plusDays(3));      // expiring
        stefan = member("Ionescu", "Ștefan", "stefan@example.com", null, yearly, TODAY.plusDays(20)); // active
        long maria = member("Pop", "Maria", "maria@example.com", null, monthly, TODAY.minusDays(5));  // expired
        member("Vasile", "Ion", "ion@example.com", null, null, null);                                   // none

        sold(ana, monthly, LocalDate.of(2026, 11, 14), 150);
        sold(stefan, yearly, LocalDate.of(2026, 11, 21), 1200);
        sold(maria, monthly, LocalDate.of(2026, 10, 7), 150);
    }

    private JsonNode call(String tool, Map<String, Object> args) {
        GymTools.Result result = tools.execute(new ToolCall("t1", tool, args));
        assertThat(result.error()).as("error from %s: %s", tool, result.json()).isFalse();
        return json.readTree(result.json());
    }

    private String error(String tool, Map<String, Object> args) {
        GymTools.Result result = tools.execute(new ToolCall("t1", tool, args));
        assertThat(result.error()).as("expected an error from %s", tool).isTrue();
        return json.readTree(result.json()).get("error").asString();
    }

    @Test
    void overviewCountsMembersByStatus() {
        JsonNode r = call("gym_overview", Map.of());
        assertThat(r.get("total_members").asInt()).isEqualTo(4);
        assertThat(r.get("active").asInt()).isEqualTo(1);
        assertThat(r.get("expiring").asInt()).isEqualTo(1);
        assertThat(r.get("expired").asInt()).isEqualTo(1);
        assertThat(r.get("none").asInt()).isEqualTo(1);
    }

    @Test
    void searchIgnoresCaseAndDiacriticsAndMatchesPhoneWithoutSpaces() {
        assertThat(call("search_members", Map.of("query", "stefan")).get("members").get(0).get("name").asString())
                .isEqualTo("Ionescu Ștefan");
        assertThat(call("search_members", Map.of("query", "POP")).get("total_matches").asInt()).isEqualTo(2);
        assertThat(call("search_members", Map.of("query", "pop ana")).get("total_matches").asInt()).isEqualTo(1);
        assertThat(call("search_members", Map.of("query", "0722111")).get("members").get(0).get("id").asLong())
                .isEqualTo(ana);
        assertThat(call("search_members", Map.of("query", "nobody")).get("total_matches").asInt()).isZero();
    }

    @Test
    void getMemberIncludesSubscriptionNamesAndHistory() {
        JsonNode r = call("get_member", Map.of("member_id", stefan));
        assertThat(r.get("subscription").asString()).isEqualTo("Yearly");
        assertThat(r.get("status").asString()).isEqualTo("active");
        assertThat(r.get("days_left").asInt()).isEqualTo(20);
        assertThat(r.get("history")).hasSize(1);
        assertThat(r.get("history").get(0).get("price").asInt()).isEqualTo(1200);
    }

    @Test
    void expiringAndExpiredUseTodayFromTheClock() {
        JsonNode expiring = call("list_expiring", Map.of());
        assertThat(expiring.get("count").asInt()).isEqualTo(1);
        assertThat(expiring.get("members").get(0).get("name").asString()).isEqualTo("Pop Ana");

        assertThat(call("list_expiring", Map.of("days", 30)).get("count").asInt()).isEqualTo(2);

        JsonNode expired = call("list_expired", Map.of("days", "30")); // numbers as strings are accepted
        assertThat(expired.get("count").asInt()).isEqualTo(1);
        assertThat(expired.get("members").get(0).get("name").asString()).isEqualTo("Pop Maria");
    }

    @Test
    void revenueSumsSubscriptionsStartedInTheRange() {
        JsonNode r = call("revenue_summary", Map.of("from", "2026-11-01", "to", "2026-11-30"));
        assertThat(r.get("total_revenue").asLong()).isEqualTo(1350);
        assertThat(r.get("subscriptions_sold").asInt()).isEqualTo(2);
        assertThat(r.get("by_subscription").get(0).get("subscription").asString()).isEqualTo("Yearly");
    }

    @Test
    void subscriptionsShowHowManyMembersHoldThem() {
        JsonNode list = call("list_subscriptions", Map.of()).get("subscriptions");
        assertThat(list).hasSize(2);
        assertThat(list.get(0).get("name").asString()).isEqualTo("Monthly");
        assertThat(list.get(0).get("members_currently_on_it").asInt()).isEqualTo(1); // Maria's has expired
    }

    @Test
    void badArgumentsComeBackAsErrorsTheModelCanRead() {
        assertThat(error("list_expiring", Map.of("days", "soon"))).contains("whole number");
        assertThat(error("list_expiring", Map.of("days", 500))).contains("between 1 and 90");
        assertThat(error("revenue_summary", Map.of("from", "November", "to", "2026-11-30"))).contains("yyyy-MM-dd");
        assertThat(error("revenue_summary", Map.of("from", "2026-12-01", "to", "2026-11-01"))).contains("before");
        assertThat(error("get_member", Map.of("member_id", 999999))).contains("No member");
        assertThat(error("search_members", Map.of())).contains("required");
        assertThat(error("delete_member", Map.of())).contains("Unknown tool");
    }

    // --- seeding ---

    private long subscription(String name, int price, int days) {
        Subscription s = new Subscription();
        s.setSubscriptionName(name);
        s.setValue(price);
        s.setLength(days);
        return subscriptions.save(s).getId();
    }

    private long member(String family, String personal, String email, String phone, Long sub, LocalDate end) {
        Member m = new Member();
        m.setFamilyName(family);
        m.setPersonalName(personal);
        m.setEmail(email);
        m.setPhone(phone);
        m.setIdSubscription(sub);
        m.setDateEnd(end);
        m.setDateStart(end == null ? null : end.minusDays(30));
        return members.save(m).getId();
    }

    private void sold(long member, long sub, LocalDate start, int price) {
        History h = new History();
        h.setIdMember(member);
        h.setIdPackage(sub);
        h.setDateStart(start);
        h.setDateEnd(start.plusDays(29));
        h.setValue(price);
        history.save(h);
    }
}
