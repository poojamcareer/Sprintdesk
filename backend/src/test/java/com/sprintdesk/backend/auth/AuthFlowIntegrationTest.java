package com.sprintdesk.backend.auth;
import com.sprintdesk.backend.BackendApplication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import jakarta.servlet.http.Cookie;

@SpringBootTest(classes = BackendApplication.class)
@ActiveProfiles("test")
class AuthFlowIntegrationTest {

    private static final String PASSWORD = "StrongPass123";
    private static final String REFRESH_COOKIE = "refresh_token";
    private static final Pattern ACCESS_TOKEN = Pattern.compile("\"accessToken\":\"([^\"]+)\"");

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    // ---------- registration ----------

    @Test
    void register_returnsUserWithoutAnyPasswordField() throws Exception {
        String email = uniqueEmail();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(email, PASSWORD)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void register_duplicateEmail_returns409() throws Exception {
        String email = registerNewUser();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(email, PASSWORD)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("An account with this email already exists"));
    }

    @Test
    void register_invalidData_returns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"\",\"email\":\"not-an-email\",\"password\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.fullName").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    // ---------- login ----------

    @Test
    void login_success_returnsBearerTokenAndHttpOnlyCookie() throws Exception {
        String email = registerNewUser();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(email, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(cookie().httpOnly(REFRESH_COOKIE, true))
                .andExpect(cookie().path(REFRESH_COOKIE, "/api/auth"));
    }

    @Test
    void login_wrongPassword_returns401() throws Exception {
        String email = registerNewUser();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(email, "WrongPassword1")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    // ---------- protected endpoint ----------

    @Test
    void me_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void me_withValidToken_returnsCurrentUser() throws Exception {
        String email = registerNewUser();
        String accessToken = accessToken(login(email, PASSWORD));

        mockMvc.perform(get("/api/users/me")
                        .header(AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void me_withTamperedToken_returns401() throws Exception {
        String email = registerNewUser();
        String accessToken = accessToken(login(email, PASSWORD));

        mockMvc.perform(get("/api/users/me")
                        .header(AUTHORIZATION, "Bearer " + accessToken + "x"))
                .andExpect(status().isUnauthorized());
    }

    // ---------- refresh tokens ----------

    @Test
    void refresh_rotatesTheToken() throws Exception {
        String email = registerNewUser();
        String first = refreshCookie(login(email, PASSWORD));

        MvcResult rotated = refresh(first);

        assertThat(rotated.getResponse().getStatus()).isEqualTo(200);
        assertThat(refreshCookie(rotated)).isNotEqualTo(first);
    }

    @Test
    void refresh_reusingOldToken_revokesAllSessions() throws Exception {
        String email = registerNewUser();
        String first = refreshCookie(login(email, PASSWORD));

        MvcResult rotated = refresh(first);
        String second = refreshCookie(rotated);

        assertThat(refresh(first).getResponse().getStatus()).isEqualTo(401);   // replay detected
        assertThat(refresh(second).getResponse().getStatus()).isEqualTo(401);  // whole session killed
    }

    @Test
    void logout_revokesTheRefreshToken() throws Exception {
        String email = registerNewUser();
        String token = refreshCookie(login(email, PASSWORD));

        mockMvc.perform(post("/api/auth/logout")
                        .cookie(new Cookie(REFRESH_COOKIE, token)))
                .andExpect(status().isNoContent());

        assertThat(refresh(token).getResponse().getStatus()).isEqualTo(401);
    }

    // ---------- profile and password ----------

    @Test
    void updateProfile_changesFullName() throws Exception {
        String email = registerNewUser();
        String accessToken = accessToken(login(email, PASSWORD));

        mockMvc.perform(patch("/api/users/me")
                        .header(AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Renamed User\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Renamed User"));
    }

    @Test
    void changePassword_revokesSessions_andAllowsLoginWithNewPassword() throws Exception {
        String email = registerNewUser();
        MvcResult login = login(email, PASSWORD);
        String accessToken = accessToken(login);
        String refreshToken = refreshCookie(login);

        mockMvc.perform(post("/api/users/me/password")
                        .header(AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(passwordJson(PASSWORD, "NewStrongPass456")))
                .andExpect(status().isNoContent());

        assertThat(refresh(refreshToken).getResponse().getStatus()).isEqualTo(401);
        assertThat(login(email, PASSWORD).getResponse().getStatus()).isEqualTo(401);
        assertThat(login(email, "NewStrongPass456").getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void changePassword_withWrongCurrentPassword_returns400() throws Exception {
        String email = registerNewUser();
        String accessToken = accessToken(login(email, PASSWORD));

        mockMvc.perform(post("/api/users/me/password")
                        .header(AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(passwordJson("NotMyPassword1", "NewStrongPass456")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Current password is incorrect"));
    }

    // ---------- helpers ----------

    private static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    private String registerNewUser() throws Exception {
        String email = uniqueEmail();
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(email, PASSWORD)))
                .andExpect(status().isCreated());
        return email;
    }

    private MvcResult login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(email, password)))
                .andReturn();
    }

    private MvcResult refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/auth/refresh")
                        .cookie(new Cookie(REFRESH_COOKIE, refreshToken)))
                .andReturn();
    }

    private String accessToken(MvcResult result) throws Exception {
        Matcher matcher = ACCESS_TOKEN.matcher(result.getResponse().getContentAsString());
        assertThat(matcher.find()).as("response contains an accessToken").isTrue();
        return matcher.group(1);
    }

    private String refreshCookie(MvcResult result) {
        Cookie cookie = result.getResponse().getCookie(REFRESH_COOKIE);
        assertThat(cookie).as("response sets the refresh cookie").isNotNull();
        return cookie.getValue();
    }

    private static String registerJson(String email, String password) {
        return """
                {"fullName":"Test User","email":"%s","password":"%s"}
                """.formatted(email, password);
    }

    private static String loginJson(String email, String password) {
        return """
                {"email":"%s","password":"%s"}
                """.formatted(email, password);
    }

    private static String passwordJson(String current, String next) {
        return """
                {"currentPassword":"%s","newPassword":"%s"}
                """.formatted(current, next);
    }
}