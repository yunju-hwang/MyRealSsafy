package com.ssafy.myrealssafy.attraction.news;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.ai.model.embedding=none",
        "app.auth.jwt-secret=synthetic-test-secret-0123456789abcdef"
})
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_TESTS", matches = "true")
class TourismNewsMySqlTests {
    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void returnsPublicNewsFilteredAndSortedWithStablePagination() throws Exception {
        long region = createRegion("뉴스 검증 지역");
        long other = createRegion("다른 지역");
        insertNews(region, "오래된 뉴스", "2026-12-01 09:00:00", "2026-12-03 09:00:00");
        insertNews(region, "새 뉴스", null, "2026-12-02 09:00:00");
        insertNews(other, "다른 지역 뉴스", null, "2026-12-08 09:00:00");

        mvc.perform(get("/api/v1/tourism-news").param("regionId", Long.toString(region)).param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].title").value("새 뉴스"))
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.hasNext").value(true));
        mvc.perform(get("/api/v1/tourism-news").param("regionId", Long.toString(region))
                        .param("size", "1").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].title").value("오래된 뉴스"))
                .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    private long createRegion(String name) {
        String code = UUID.randomUUID().toString().substring(0, 12);
        jdbc.update("INSERT INTO regions (region_code, region_name, region_level) VALUES (?, ?, 1)", code, name);
        return jdbc.queryForObject("SELECT region_id FROM regions WHERE region_code = ?", Long.class, code);
    }

    private void insertNews(long regionId, String title, String published, String collected) {
        String url = "https://example.com/news/" + UUID.randomUUID();
        jdbc.update("""
                INSERT INTO tourism_news (region_id, title, source_url, source_url_hash, published_at, collected_at)
                VALUES (?, ?, ?, SHA2(?, 256), ?, ?)
                """, regionId, title, url, url, published, collected);
    }
}
