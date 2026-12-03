package com.ubcmmhcsoftware.feedback;

import com.ubcmmhcsoftware.feedback.entity.Feedback;
import com.ubcmmhcsoftware.feedback.enums.FeedbackStatus;
import com.ubcmmhcsoftware.feedback.enums.FeedbackType;
import com.ubcmmhcsoftware.feedback.repository.FeedbackRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Public anonymous feedback (/api/feedback) and admin triage (/api/admin/feedback).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class FeedbackApiTests {

    /** Each test posts from its own address so the per-client rate limit doesn't leak between tests. */
    private static final AtomicInteger NEXT_IP = new AtomicInteger(1);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FeedbackRepository feedbackRepository;

    @Value("${feedback.rate-limit.per-client:10}")
    private int perClientLimit;

    private static RequestPostProcessor freshClient() {
        String ip = "10.20." + (NEXT_IP.get() / 250) + "." + (NEXT_IP.getAndIncrement() % 250 + 1);
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }

    private static String body(String type, String eventName, Integer rating, String message, String website) {
        return """
                {"type":%s,"eventName":%s,"rating":%s,"message":%s,"website":%s}
                """.formatted(json(type), json(eventName), rating, json(message), json(website));
    }

    private static String json(String value) {
        return value == null ? "null" : "\"" + value.replace("\"", "\\\"") + "\"";
    }

    private Feedback findByMessage(String message) {
        return feedbackRepository.findAll().stream()
                .filter(f -> f.getMessage().equals(message))
                .findFirst()
                .orElse(null);
    }

    @Test
    void anonymousEventFeedbackIsStoredWithoutSignIn() throws Exception {
        String message = "Loved the journaling night " + UUID.randomUUID();
        mockMvc.perform(post("/api/feedback").with(freshClient())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("event", "  Journaling Night  ", 5, "  " + message + "  ", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Thanks for your feedback"));

        Feedback saved = findByMessage(message);
        assertThat(saved).isNotNull();
        assertThat(saved.getType()).isEqualTo(FeedbackType.EVENT);
        assertThat(saved.getEventName()).isEqualTo("Journaling Night");
        assertThat(saved.getRating()).isEqualTo(5);
        assertThat(saved.getStatus()).isEqualTo(FeedbackStatus.NEW);
        assertThat(saved.getCreatedAt()).isEqualTo(saved.getCreatedAt().truncatedTo(ChronoUnit.HOURS));
    }

    @Test
    void anonymousWebsiteFeedbackIsStoredWithoutSignIn() throws Exception {
        String message = "The resources link is broken " + UUID.randomUUID();
        mockMvc.perform(post("/api/feedback").with(freshClient())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("website", "Should be ignored", 4, message, null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Thanks for your feedback"));

        Feedback saved = findByMessage(message);
        assertThat(saved).isNotNull();
        assertThat(saved.getType()).isEqualTo(FeedbackType.WEBSITE);
        assertThat(saved.getEventName()).isNull();
        assertThat(saved.getRating()).isEqualTo(4);
    }

    @Test
    void signedInUsersStayAnonymous() throws Exception {
        String email = "feedback-" + System.nanoTime() + "@mmhc.test";
        String credentials = """
                {"email":"%s","password":"Password123!"}
                """.formatted(email);
        mockMvc.perform(post("/api/auth/register-user").contentType(MediaType.APPLICATION_JSON).content(credentials))
                .andExpect(status().isOk());
        Cookie jwt = mockMvc.perform(post("/api/auth/login-user")
                        .contentType(MediaType.APPLICATION_JSON).content(credentials))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("JWT");
        assertThat(jwt).isNotNull();

        String message = "Signed in but should stay anonymous " + UUID.randomUUID();
        mockMvc.perform(post("/api/feedback").with(freshClient()).cookie(jwt)
                        .header("User-Agent", "FeedbackTest/1.0")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("general", null, null, message, null)))
                .andExpect(status().isCreated());

        // Stored like any other submission: content only. FeedbackEntityPrivacyTest pins the
        // column list, so there is nowhere for the user id, email, cookie or user agent to go.
        Feedback saved = findByMessage(message);
        assertThat(saved).isNotNull();
        assertThat(saved.getType()).isEqualTo(FeedbackType.GENERAL);
    }

    @Test
    void generalFeedbackDropsEventName() throws Exception {
        String message = "More hikes please, they are great " + UUID.randomUUID();
        mockMvc.perform(post("/api/feedback").with(freshClient())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("general", "Should be ignored", null, message, null)))
                .andExpect(status().isCreated());

        Feedback saved = findByMessage(message);
        assertThat(saved).isNotNull();
        assertThat(saved.getType()).isEqualTo(FeedbackType.GENERAL);
        assertThat(saved.getEventName()).isNull();
        assertThat(saved.getRating()).isNull();
    }

    @Test
    void filledHoneypotLooksSuccessfulButStoresNothing() throws Exception {
        long before = feedbackRepository.count();
        mockMvc.perform(post("/api/feedback").with(freshClient())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("general", null, null, "Buy cheap watches at spam.example", "https://spam.example")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Thanks for your feedback"));
        // Even an invalid body gets a 2xx when the honeypot is filled.
        mockMvc.perform(post("/api/feedback").with(freshClient())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("general", null, 99, "short", "spam")))
                .andExpect(status().isCreated());
        assertThat(feedbackRepository.count()).isEqualTo(before);
    }

    @Test
    void invalidSubmissionsAreRejected() throws Exception {
        List<String> invalidBodies = List.of(
                body("general", null, null, "too short", null),
                body("general", null, null, "          a          ", null),
                body("general", null, null, "x".repeat(2001), null),
                body("event", "x".repeat(201), null, "A long enough message here", null),
                body("event", null, 0, "A long enough message here", null),
                body("event", null, 6, "A long enough message here", null),
                body(null, null, null, "A long enough message here", null));
        for (String invalid : invalidBodies) {
            mockMvc.perform(post("/api/feedback").with(freshClient())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(invalid))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").isString());
        }

        mockMvc.perform(post("/api/feedback").with(freshClient())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("complaint", null, null, "A long enough message here", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Invalid request body"));
    }

    @Test
    void tooManySubmissionsFromOneClientAreRateLimited() throws Exception {
        RequestPostProcessor client = freshClient();
        for (int i = 0; i < perClientLimit; i++) {
            mockMvc.perform(post("/api/feedback").with(client)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body("general", null, null, "Rate limit check number " + i, null)))
                    .andExpect(status().isCreated());
        }
        mockMvc.perform(post("/api/feedback").with(client)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("general", null, null, "One submission too many", null)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error").isString());

        // Someone else is unaffected.
        mockMvc.perform(post("/api/feedback").with(freshClient())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("general", null, null, "A different person entirely", null)))
                .andExpect(status().isCreated());
    }

    @Test
    void adminFeedbackRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/admin/feedback"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/admin/feedback/" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REVIEWED\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "member@mmhc.test", authorities = "ROLE_USER")
    void adminFeedbackRequiresAdminRole() throws Exception {
        mockMvc.perform(get("/api/admin/feedback"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin@mmhc.test", authorities = "ROLE_ADMIN")
    void adminCanListNewestFirstFilterAndTriage() throws Exception {
        Instant now = Instant.now().truncatedTo(ChronoUnit.HOURS);
        Feedback older = feedbackRepository.save(Feedback.builder()
                .type(FeedbackType.EVENT).eventName("Book Talk").rating(4)
                .message("Older event feedback " + UUID.randomUUID())
                .status(FeedbackStatus.NEW).createdAt(now.minus(2, ChronoUnit.DAYS)).build());
        Feedback newer = feedbackRepository.save(Feedback.builder()
                .type(FeedbackType.EVENT).eventName("Run Club").rating(5)
                .message("Newer event feedback " + UUID.randomUUID())
                .status(FeedbackStatus.NEW).createdAt(now.plus(1, ChronoUnit.DAYS)).build());
        Feedback general = feedbackRepository.save(Feedback.builder()
                .type(FeedbackType.GENERAL)
                .message("General suggestion " + UUID.randomUUID())
                .status(FeedbackStatus.NEW).createdAt(now).build());
        Feedback website = feedbackRepository.save(Feedback.builder()
                .type(FeedbackType.WEBSITE)
                .message("Website suggestion " + UUID.randomUUID())
                .status(FeedbackStatus.NEW).createdAt(now.minus(1, ChronoUnit.DAYS)).build());

        mockMvc.perform(get("/api/admin/feedback").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(newer.getId().toString()))
                .andExpect(jsonPath("$.items[0].type").value("event"))
                .andExpect(jsonPath("$.items[0].eventName").value("Run Club"))
                .andExpect(jsonPath("$.items[0].status").value("NEW"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(100))
                .andExpect(jsonPath("$.totalElements").isNumber());

        mockMvc.perform(get("/api/admin/feedback").param("type", "event").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id", hasItem(older.getId().toString())))
                .andExpect(jsonPath("$.items[*].id", not(hasItem(general.getId().toString()))))
                .andExpect(jsonPath("$.items[*].id", not(hasItem(website.getId().toString()))));

        mockMvc.perform(get("/api/admin/feedback").param("type", "website").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id", hasItem(website.getId().toString())))
                .andExpect(jsonPath("$.items[*].id", not(hasItem(older.getId().toString()))))
                .andExpect(jsonPath("$.items[*].id", not(hasItem(general.getId().toString()))));

        mockMvc.perform(patch("/api/admin/feedback/" + older.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REVIEWED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVIEWED"));
        assertThat(feedbackRepository.findById(older.getId()).orElseThrow().getStatus())
                .isEqualTo(FeedbackStatus.REVIEWED);

        mockMvc.perform(get("/api/admin/feedback").param("status", "reviewed").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id", hasItem(older.getId().toString())))
                .andExpect(jsonPath("$.items[*].id", not(hasItem(newer.getId().toString()))));

        mockMvc.perform(patch("/api/admin/feedback/" + general.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ARCHIVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
    }

    @Test
    @WithMockUser(username = "admin@mmhc.test", authorities = "ROLE_ADMIN")
    void adminGetsClearErrorsForBadInput() throws Exception {
        mockMvc.perform(get("/api/admin/feedback").param("type", "complaint"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Invalid type. Must be website, event or general"));
        mockMvc.perform(get("/api/admin/feedback").param("status", "DONE"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/admin/feedback/" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REVIEWED\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Feedback not found"));
        mockMvc.perform(patch("/api/admin/feedback/not-a-uuid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REVIEWED\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/admin/feedback/" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DONE\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/admin/feedback/" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
