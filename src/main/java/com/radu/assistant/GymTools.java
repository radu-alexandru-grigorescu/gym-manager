package com.radu.assistant;

import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.radu.assistant.model.ToolCall;
import com.radu.assistant.model.ToolSpec;
import com.radu.model.History;
import com.radu.model.Member;
import com.radu.model.Subscription;
import com.radu.repository.HistoryRepository;
import com.radu.repository.MemberRepository;
import com.radu.repository.SubscriptionRepository;

import tools.jackson.databind.ObjectMapper;

/**
 * The tools the assistant can call. All of them are read-only: the model can look things up but cannot
 * change data. Results are compact JSON; bad arguments come back as {"error": ...} so the model can retry.
 *
 * Status rules match the frontend (utils.ts): no end date = "none", ended before today = "expired",
 * ends within 7 days = "expiring", otherwise "active".
 */
@Component
public class GymTools {

    static final int EXPIRING_DAYS = 7;
    private static final int MAX_LIST = 50;

    private final MemberRepository members;
    private final SubscriptionRepository subscriptions;
    private final HistoryRepository history;
    private final Clock clock;
    private final ObjectMapper json;
    private final List<ToolSpec> specs;

    public GymTools(MemberRepository members, SubscriptionRepository subscriptions, HistoryRepository history,
                    Clock clock, ObjectMapper json) {
        this.members = members;
        this.subscriptions = subscriptions;
        this.history = history;
        this.clock = clock;
        this.json = json;
        this.specs = List.of(
                new ToolSpec("gym_overview",
                        "Counts of members by subscription status (active, expiring within 7 days, expired, "
                                + "no subscription). Use for general questions about how the gym is doing.",
                        schema(Map.of(), List.of())),
                new ToolSpec("search_members",
                        "Find members by name, email or phone (partial, case- and accent-insensitive). "
                                + "Returns up to 20 matches with their current subscription and status. "
                                + "Use this to find a member's id before calling get_member.",
                        schema(Map.of("query", prop("string", "Part of a name, email or phone number")),
                                List.of("query"))),
                new ToolSpec("get_member",
                        "Full details of one member: contact data, current subscription, status and the "
                                + "history of all subscriptions they bought (newest first).",
                        schema(Map.of("member_id", prop("integer", "The member's id, from search_members")),
                                List.of("member_id"))),
                new ToolSpec("list_expiring",
                        "Members whose subscription ends between today and the given number of days from today, "
                                + "soonest first.",
                        schema(Map.of("days", prop("integer", "How many days ahead to look, 1-90. Default 7.")),
                                List.of())),
                new ToolSpec("list_expired",
                        "Members whose subscription ended within the given number of days before today, "
                                + "most recent first. Good for finding people to contact about renewing.",
                        schema(Map.of("days", prop("integer", "How many days back to look, 1-365. Default 30.")),
                                List.of())),
                new ToolSpec("revenue_summary",
                        "Money from subscriptions sold between two dates (inclusive), by subscription start date: "
                                + "total, number sold and a breakdown per subscription type. Amounts are in RON.",
                        schema(Map.of(
                                        "from", prop("string", "First day, yyyy-MM-dd"),
                                        "to", prop("string", "Last day, yyyy-MM-dd")),
                                List.of("from", "to"))),
                new ToolSpec("list_subscriptions",
                        "All subscription types the gym sells: price (RON), length in days, number of sessions "
                                + "(null = unlimited) and how many members currently hold each.",
                        schema(Map.of(), List.of())));
    }

    public List<ToolSpec> specs() {
        return specs;
    }

    /** Result of one tool call: JSON for the model, and whether it was an error. */
    public record Result(String json, boolean error) {
    }

    @Transactional(readOnly = true)
    public Result execute(ToolCall call) {
        try {
            Object result = switch (call.name()) {
                case "gym_overview" -> gymOverview();
                case "search_members" -> searchMembers(stringArg(call.arguments(), "query"));
                case "get_member" -> getMember(longArg(call.arguments(), "member_id"));
                case "list_expiring" -> listExpiring(intArg(call.arguments(), "days", 7, 1, 90));
                case "list_expired" -> listExpired(intArg(call.arguments(), "days", 30, 1, 365));
                case "revenue_summary" -> revenueSummary(
                        dateArg(call.arguments(), "from"), dateArg(call.arguments(), "to"));
                case "list_subscriptions" -> listSubscriptions();
                default -> throw new IllegalArgumentException("Unknown tool '" + call.name()
                        + "'. Available: " + specs.stream().map(ToolSpec::name).collect(Collectors.joining(", ")));
            };
            return new Result(json.writeValueAsString(result), false);
        } catch (IllegalArgumentException e) {
            return new Result(json.writeValueAsString(Map.of("error", e.getMessage())), true);
        }
    }

    // --- tools ---

    private Map<String, Object> gymOverview() {
        LocalDate today = today();
        Map<String, Long> counts = members.findAll().stream()
                .collect(Collectors.groupingBy(m -> status(m, today), Collectors.counting()));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("today", today.toString());
        out.put("total_members", counts.values().stream().mapToLong(Long::longValue).sum());
        for (String s : List.of("active", "expiring", "expired", "none")) out.put(s, counts.getOrDefault(s, 0L));
        out.put("note", "'expiring' = ends within " + EXPIRING_DAYS + " days and is not counted in 'active'");
        return out;
    }

    private Map<String, Object> searchMembers(String query) {
        List<String> terms = List.of(normalize(query).split("\\s+")).stream().filter(t -> !t.isBlank()).toList();
        if (terms.isEmpty()) throw new IllegalArgumentException("query must not be empty");
        Map<Long, String> subNames = subscriptionNames();
        LocalDate today = today();
        List<Member> matches = members.findAll().stream()
                .filter(m -> {
                    String haystack = normalize(String.join(" ", nz(m.getFamilyName()), nz(m.getPersonalName()),
                            nz(m.getEmail()), nz(m.getPhone()).replaceAll("[\\s.-]", "")));
                    return terms.stream().allMatch(haystack::contains);
                })
                .sorted(Comparator.comparing(Member::getFamilyName, String.CASE_INSENSITIVE_ORDER))
                .toList();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total_matches", matches.size());
        out.put("members", matches.stream().limit(20).map(m -> summary(m, subNames, today)).toList());
        return out;
    }

    private Map<String, Object> getMember(long id) {
        Member m = members.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("No member with id " + id));
        Map<Long, String> subNames = subscriptionNames();
        Map<String, Object> out = summary(m, subNames, today());
        out.put("registered", m.getDateRegister());
        out.put("notes", m.getObservations());
        out.put("history", history.findByIdMemberOrderByDateStartDesc(id).stream().map(h -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("subscription", subNames.get(h.getIdPackage()));
            row.put("start", h.getDateStart());
            row.put("end", h.getDateEnd());
            row.put("price", h.getValue());
            return row;
        }).toList());
        return out;
    }

    private Map<String, Object> listExpiring(int days) {
        LocalDate today = today();
        return memberList(today, m -> m.getDateEnd() != null
                        && !m.getDateEnd().isBefore(today) && !m.getDateEnd().isAfter(today.plusDays(days)),
                Comparator.comparing(Member::getDateEnd),
                Map.of("from", today.toString(), "to", today.plusDays(days).toString()));
    }

    private Map<String, Object> listExpired(int days) {
        LocalDate today = today();
        return memberList(today, m -> m.getDateEnd() != null
                        && m.getDateEnd().isBefore(today) && !m.getDateEnd().isBefore(today.minusDays(days)),
                Comparator.comparing(Member::getDateEnd).reversed(),
                Map.of("from", today.minusDays(days).toString(), "to", today.minusDays(1).toString()));
    }

    private Map<String, Object> revenueSummary(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) throw new IllegalArgumentException("'to' must not be before 'from'");
        Map<Long, String> subNames = subscriptionNames();
        List<History> sold = history.findAll().stream()
                .filter(h -> h.getDateStart() != null
                        && !h.getDateStart().isBefore(from) && !h.getDateStart().isAfter(to))
                .toList();
        Map<String, List<History>> bySub = sold.stream().collect(Collectors.groupingBy(
                h -> Objects.requireNonNullElse(subNames.get(h.getIdPackage()), "Unknown (#" + h.getIdPackage() + ")")));
        List<Map<String, Object>> breakdown = new ArrayList<>();
        bySub.forEach((name, rows) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("subscription", name);
            row.put("sold", rows.size());
            row.put("revenue", sum(rows));
            breakdown.add(row);
        });
        breakdown.sort(Comparator.comparing((Map<String, Object> r) -> (Long) r.get("revenue")).reversed());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("from", from.toString());
        out.put("to", to.toString());
        out.put("currency", "RON");
        out.put("total_revenue", sum(sold));
        out.put("subscriptions_sold", sold.size());
        out.put("by_subscription", breakdown);
        return out;
    }

    private Map<String, Object> listSubscriptions() {
        LocalDate today = today();
        Map<Long, Long> holders = members.findAll().stream()
                .filter(m -> m.getIdSubscription() != null && m.getDateEnd() != null && !m.getDateEnd().isBefore(today))
                .collect(Collectors.groupingBy(Member::getIdSubscription, Collectors.counting()));
        return Map.of("subscriptions", subscriptions.findAll().stream()
                .sorted(Comparator.comparing(Subscription::getId))
                .map(s -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", s.getId());
                    row.put("name", s.getSubscriptionName());
                    row.put("price", s.getValue());
                    row.put("length_days", s.getLength());
                    row.put("sessions", s.getNumberOfAppointments());
                    row.put("members_currently_on_it", holders.getOrDefault(s.getId(), 0L));
                    return row;
                }).toList());
    }

    // --- helpers ---

    private Map<String, Object> memberList(LocalDate today, Predicate<Member> filter,
                                           Comparator<Member> order, Map<String, Object> range) {
        Map<Long, String> subNames = subscriptionNames();
        List<Member> found = members.findAll().stream().filter(filter).sorted(order).toList();
        Map<String, Object> out = new LinkedHashMap<>(range);
        out.put("count", found.size());
        out.put("members", found.stream().limit(MAX_LIST).map(m -> summary(m, subNames, today)).toList());
        if (found.size() > MAX_LIST) out.put("truncated", "only the first " + MAX_LIST + " are listed");
        return out;
    }

    private Map<String, Object> summary(Member m, Map<Long, String> subNames, LocalDate today) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", m.getId());
        row.put("name", (nz(m.getFamilyName()) + " " + nz(m.getPersonalName())).trim());
        row.put("email", m.getEmail());
        row.put("phone", m.getPhone());
        row.put("subscription", m.getIdSubscription() == null ? null : subNames.get(m.getIdSubscription()));
        row.put("start", m.getDateStart());
        row.put("end", m.getDateEnd());
        row.put("status", status(m, today));
        if (m.getDateEnd() != null) row.put("days_left", ChronoUnit.DAYS.between(today, m.getDateEnd()));
        return row;
    }

    static String status(Member m, LocalDate today) {
        if (m.getDateEnd() == null) return "none";
        if (m.getDateEnd().isBefore(today)) return "expired";
        if (!m.getDateEnd().isAfter(today.plusDays(EXPIRING_DAYS))) return "expiring";
        return "active";
    }

    private Map<Long, String> subscriptionNames() {
        return subscriptions.findAll().stream()
                .collect(Collectors.toMap(Subscription::getId, Subscription::getSubscriptionName, (a, b) -> a));
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private static long sum(List<History> rows) {
        return rows.stream().map(History::getValue).filter(Objects::nonNull).mapToLong(Integer::longValue).sum();
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    /** Lower case without diacritics, so "stefan" finds "Ștefan". */
    static String normalize(String s) {
        return Normalizer.normalize(nz(s), Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private static Map<String, Object> schema(Map<String, Object> properties, List<String> required) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", required);
        return schema;
    }

    private static Map<String, Object> prop(String type, String description) {
        return Map.of("type", type, "description", description);
    }

    // Models send numbers as numbers or strings; accept both and explain anything else.

    private static String stringArg(Map<String, Object> args, String name) {
        Object v = args.get(name);
        if (v == null || v.toString().isBlank()) throw new IllegalArgumentException("'" + name + "' is required");
        return v.toString();
    }

    private static long longArg(Map<String, Object> args, String name) {
        return parseWholeNumber(args.get(name), name);
    }

    private static int intArg(Map<String, Object> args, String name, int dflt, int min, int max) {
        Object v = args.get(name);
        if (v == null || v.toString().isBlank()) return dflt;
        long n = parseWholeNumber(v, name);
        if (n < min || n > max) throw new IllegalArgumentException("'" + name + "' must be between " + min + " and " + max);
        return (int) n;
    }

    private static long parseWholeNumber(Object v, String name) {
        if (v == null) throw new IllegalArgumentException("'" + name + "' is required");
        if (v instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(v.toString().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + name + "' must be a whole number, got '" + v + "'");
        }
    }

    private static LocalDate dateArg(Map<String, Object> args, String name) {
        String v = stringArg(args, name);
        try {
            return LocalDate.parse(v.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("'" + name + "' must be a date as yyyy-MM-dd, got '" + v + "'");
        }
    }
}
