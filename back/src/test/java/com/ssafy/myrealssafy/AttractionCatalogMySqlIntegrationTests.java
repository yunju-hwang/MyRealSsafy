package com.ssafy.myrealssafy;

import com.ssafy.myrealssafy.attraction.dto.AttractionSearch.EnvironmentType;
import com.ssafy.myrealssafy.attraction.service.AttractionCatalogService;
import com.ssafy.myrealssafy.attraction.mapper.AttractionCatalogMapper;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_TESTS", matches = "true")
@Transactional
class AttractionCatalogMySqlIntegrationTests {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AttractionCatalogService catalog;

    @Autowired
    private AttractionCatalogMapper attractionMapper;

    @Test
    void searchesActiveChildRegionAttractionsAndReturnsThumbnail() {
        String code = "test-" + UUID.randomUUID().toString().substring(0, 12);
        jdbc.update("INSERT INTO regions (region_code, region_name, region_level) VALUES (?, '검증시', 1)", code);
        long parentId = jdbc.queryForObject("SELECT region_id FROM regions WHERE region_code = ?", Long.class, code);
        jdbc.update("""
                INSERT INTO regions (parent_region_id, region_code, region_name, region_level)
                VALUES (?, ?, '검증구', 2)
                """, parentId, code + "-child");
        long regionId = catalog.regions(parentId).get(0).regionId();
        int typeId = ThreadLocalRandom.current().nextInt(1_000_000, Integer.MAX_VALUE);
        jdbc.update("INSERT INTO attraction_types (type_id, type_name) VALUES (?, ?)", typeId, code);
        long contentId = ThreadLocalRandom.current().nextLong(1_000_000_000L, Long.MAX_VALUE);
        jdbc.update("""
                INSERT INTO attractions (content_id, region_id, type_id, title, latitude, longitude, indoor_type)
                VALUES (?, ?, ?, ?, 35.16, 129.16, 'INDOOR')
                """, contentId, regionId, typeId, code + " 미술관");
        long attractionId = jdbc.queryForObject(
                "SELECT attraction_id FROM attractions WHERE content_id = ?", Long.class, contentId);
        jdbc.update("INSERT INTO attraction_images (attraction_id, image_url, is_thumbnail) VALUES (?, ?, TRUE)",
                attractionId, "https://example.com/test-thumbnail.png");

        var page = catalog.search(parentId, typeId, "미술관", EnvironmentType.INDOOR, 0, 20, "name,asc", null);
        assertEquals(1, page.totalElements());
        assertEquals(attractionId, page.content().get(0).attractionId());
        assertEquals("https://example.com/test-thumbnail.png", page.content().get(0).thumbnailUrl());
        assertFalse(page.content().get(0).bookmarked());

        var nearby = catalog.nearby(35.16, 129.16, 1000, (long) typeId, 0, 20);
        assertEquals(1, nearby.totalElements());
        assertEquals(attractionId, nearby.content().get(0).attractionId());
        assertEquals(0.0, nearby.content().get(0).distanceMeters());

        var detail = catalog.detail(attractionId, null);
        assertEquals("검증구", detail.regionName());
        assertEquals(java.util.List.of("https://example.com/test-thumbnail.png"), detail.imageUrls());
        assertFalse(detail.bookmarked());

        String email = code + "@example.com";
        jdbc.update("INSERT INTO members (email, nickname) VALUES (?, ?)", email, code);
        long memberId = jdbc.queryForObject("SELECT member_id FROM members WHERE email = ?", Long.class, email);
        catalog.addBookmark(memberId, attractionId);
        var bookmarks = catalog.bookmarks(memberId, 0, 20, "createdAt,desc");
        assertEquals(1, bookmarks.totalElements());
        assertEquals(attractionId, bookmarks.content().get(0).attractionId());
        assertTrue(catalog.detail(attractionId, memberId).bookmarked());
        var ranked = attractionMapper.findRecommendations(parentId, typeId, java.util.Map.of(typeId, 5), 10);
        assertEquals(attractionId, ranked.get(0).attractionId());
        assertEquals(5, ranked.get(0).score());
        assertEquals(1L, ranked.get(0).popularity());

        catalog.removeBookmark(memberId, attractionId);
        assertEquals(0, catalog.bookmarks(memberId, 0, 20, "createdAt,desc").totalElements());

        jdbc.update("UPDATE attractions SET is_active = FALSE WHERE attraction_id = ?", attractionId);
        assertEquals(0, catalog.search(parentId, typeId, "미술관", EnvironmentType.INDOOR, 0, 20, "name,asc", null)
                .totalElements());
    }
}
