package com.radu.demo;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Random;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.radu.model.History;
import com.radu.model.Member;
import com.radu.model.Subscription;
import com.radu.model.User;
import com.radu.repository.HistoryRepository;
import com.radu.repository.MemberRepository;
import com.radu.repository.SubscriptionRepository;
import com.radu.repository.UserRepository;

/**
 * Fills the demo database with made-up data: a demo/demo login, five subscription types and about
 * forty members with a year of renewals. Dates are relative to today, so there are always members
 * expiring this week, recently expired ones and revenue last month. A fixed random seed makes the
 * data the same on every start.
 *
 * Runs in two profiles:
 * - "demo": the in-memory demo database, including a demo/demo login.
 * - "seed-demo-data": the configured (MySQL) database, members and subscriptions only, no login.
 *   Start once with -Dspring-boot.run.profiles=seed-demo-data to fill an empty database.
 * Either way it does nothing if there are already members.
 */
@Component
@Profile({ "demo", "seed-demo-data" })
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private static final String[] FAMILY = { "Popescu", "Ionescu", "Popa", "Dumitru", "Stan", "Stoica", "Gheorghe",
            "Rusu", "Munteanu", "Matei", "Constantin", "Șerban", "Marin", "Tudor", "Dobre", "Barbu", "Nistor",
            "Florea", "Ene", "Dinu", "Lungu", "Moldovan", "Ciobanu", "Toma" };
    private static final String[] PERSONAL = { "Andrei", "Maria", "Alexandru", "Elena", "Ioana", "Mihai", "Ana",
            "Ștefan", "Cristina", "Gabriel", "Daniela", "Răzvan", "Bianca", "Vlad", "Irina", "Tudor", "Larisa",
            "Cătălin", "Diana", "Sorin", "Alina", "Bogdan", "Oana", "Radu" };

    private record Plan(String name, int price, int days, Integer sessions, int weight) {
    }

    private static final List<Plan> PLANS = List.of(
            new Plan("Monthly unlimited", 150, 30, null, 40),
            new Plan("Monthly 12 sessions", 110, 30, 12, 20),
            new Plan("Student monthly", 100, 30, null, 15),
            new Plan("Quarterly", 400, 90, null, 15),
            new Plan("Yearly", 1400, 365, null, 10));

    private final UserRepository users;
    private final SubscriptionRepository subscriptions;
    private final MemberRepository members;
    private final HistoryRepository history;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final Environment environment;

    public DemoDataSeeder(UserRepository users, SubscriptionRepository subscriptions, MemberRepository members,
                          HistoryRepository history, PasswordEncoder passwordEncoder, Clock clock,
                          Environment environment) {
        this.users = users;
        this.subscriptions = subscriptions;
        this.members = members;
        this.history = history;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.environment = environment;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (members.count() > 0) {
            log.info("Demo data: skipped, the database already has members.");
            return;
        }
        LocalDate today = LocalDate.now(clock);
        Random random = new Random(42);

        if (environment.matchesProfiles("demo") && users.findByUsername("demo").isEmpty()) {
            users.save(new User("demo", "Demo", "User", passwordEncoder.encode("demo"), "ADMIN", "demo@example.com"));
        }

        List<Subscription> subs = PLANS.stream().map(p -> {
            Subscription s = new Subscription();
            s.setSubscriptionName(p.name());
            s.setValue(p.price());
            s.setLength(p.days());
            s.setNumberOfAppointments(p.sessions());
            return subscriptions.save(s);
        }).toList();

        int count = 40;
        for (int i = 0; i < count; i++) {
            String family = FAMILY[i % FAMILY.length];
            String personal = PERSONAL[(i * 7 + i / FAMILY.length) % PERSONAL.length];
            Member m = new Member();
            m.setFamilyName(family);
            m.setPersonalName(personal);
            m.setEmail(ascii(personal + "." + family).toLowerCase() + (i >= FAMILY.length ? i : "") + "@example.com");
            m.setPhone(String.format("07%02d %03d %03d", 20 + random.nextInt(60), random.nextInt(1000), random.nextInt(1000)));
            LocalDate registered = today.minusDays(30 + random.nextInt(400));
            m.setDateRegister(registered);
            m = members.save(m);

            if (i % 13 == 12) continue; // a few members never bought a subscription

            // Renew back to back from registration, sometimes with a gap, until today; some members stop.
            LocalDate start = registered;
            Plan plan = pick(random);
            History last = null;
            boolean quits = random.nextInt(4) == 0;
            LocalDate quitAfter = quits ? today.minusDays(random.nextInt(120)) : today;
            while (!start.isAfter(quitAfter)) {
                int index = PLANS.indexOf(plan);
                History h = new History();
                h.setIdMember(m.getId());
                h.setIdPackage(subs.get(index).getId());
                h.setDateStart(start);
                h.setDateEnd(start.plusDays(plan.days() - 1));
                h.setValue(plan.price());
                last = history.save(h);
                start = h.getDateEnd().plusDays(1 + (random.nextInt(5) == 0 ? random.nextInt(20) : 0));
                if (random.nextInt(6) == 0) plan = pick(random);
            }
            if (last != null) {
                m.setIdSubscription(last.getIdPackage());
                m.setDateStart(last.getDateStart());
                m.setDateEnd(last.getDateEnd());
                members.save(m);
            }
        }
        log.info("Demo data: {} members, {} subscription types, {} history entries.{}",
                members.count(), subscriptions.count(), history.count(),
                environment.matchesProfiles("demo") ? " Sign in as demo / demo." : "");
    }

    private static Plan pick(Random random) {
        int total = PLANS.stream().mapToInt(Plan::weight).sum();
        int r = random.nextInt(total);
        for (Plan p : PLANS) {
            r -= p.weight();
            if (r < 0) return p;
        }
        return PLANS.getFirst();
    }

    private static String ascii(String s) {
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }
}
