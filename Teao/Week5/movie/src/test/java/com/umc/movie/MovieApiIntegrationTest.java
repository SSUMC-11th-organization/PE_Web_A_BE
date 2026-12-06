package com.umc.movie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.movie.entity.Favorite;
import com.umc.movie.entity.Member;
import com.umc.movie.repository.FavoriteRepository;
import com.umc.movie.repository.MemberRepository;
import com.umc.movie.repository.RatingRepository;
import com.umc.movie.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "app.cors.allowed-origins=https://movies.example.com")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MovieApiIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private MemberRepository members;
    @Autowired private FavoriteRepository favorites;
    @Autowired private RatingRepository ratings;
    @Autowired private JwtUtil jwtUtil;

    private Member member;
    private String authorization;

    @BeforeEach
    void setUp() {
        member = members.save(Member.builder()
                .email("week9-test@example.com").password("unused").nickname("테스트회원").build());
        authorization = "Bearer " + jwtUtil.createAccessToken(member.getMemberId(), member.getEmail());
    }

    @Test
    void rejectsFavoriteCreationWithoutToken() throws Exception {
        mockMvc.perform(postJson("/favorites", """
                {"movieId":550}
                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH401_2"));
    }

    @Test
    void createsFavoriteForTokenOwner() throws Exception {
        mockMvc.perform(postJson("/favorites", """
                {"movieId":550}
                """).header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("COMMON201"))
                .andExpect(jsonPath("$.result.movieId").value(550));
        assertThat(favorites.existsByMember_MemberIdAndMovieId(member.getMemberId(), 550L)).isTrue();
    }

    @Test
    void rejectsDuplicateFavoriteWithConflictCode() throws Exception {
        favorites.save(Favorite.builder().member(member).movieId(550L).build());

        mockMvc.perform(postJson("/favorites", """
                {"movieId":550}
                """).header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("FAVORITE409_1"));
    }

    @Test
    void returnsFalseForUnfavoritedMovie() throws Exception {
        mockMvc.perform(get("/favorites/550").header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.isFavorite").value(false));
    }

    @Test
    void exposesPublicDocsWithBearerOnlyForProtectedOperations() throws Exception {
        mockMvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.paths['/favorites'].post.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/favorites'].post.responses['409'].description")
                        .value(org.hamcrest.Matchers.containsString("FAVORITE409_1")))
                .andExpect(jsonPath("$.paths['/members/{memberId}/ratings'].get.security").doesNotExist())
                .andExpect(jsonPath("$.paths['/auth/login'].post.security").doesNotExist());
    }

    @Test
    void rejectsRatingCreationWithoutToken() throws Exception {
        mockMvc.perform(postJson("/ratings", """
                {"movieId":550,"score":4}
                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH401_2"));
    }

    @Test
    void createsRatingForTokenOwner() throws Exception {
        mockMvc.perform(postJson("/ratings", """
                {"movieId":550,"score":4}
                """).header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("COMMON201"))
                .andExpect(jsonPath("$.result.movieId").value(550));
        assertThat(ratings.existsByMember_MemberIdAndMovieId(member.getMemberId(), 550L)).isTrue();
    }

    @Test
    void acceptsConfiguredOriginAndRejectsOtherOrigins() throws Exception {
        mockMvc.perform(options("/ratings")
                        .header(HttpHeaders.ORIGIN, "https://movies.example.com")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://movies.example.com"));

        mockMvc.perform(options("/ratings")
                        .header(HttpHeaders.ORIGIN, "https://other.example.com")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden());
    }

    private MockHttpServletRequestBuilder postJson(String path, String body) {
        return post(path).contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
