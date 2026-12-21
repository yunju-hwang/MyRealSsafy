package com.ssafy.myrealssafy.attraction.tour;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.ssafy.myrealssafy.attraction.mapper.TourImportMapper;
import java.util.List;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class TourImportTests {
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void parsesSingleItemAndRejectsProviderErrors() {
        var page = TourApiClient.parse(json.readTree("""
                {"response":{"header":{"resultCode":"0000"},"body":
                  {"totalCount":"1","items":{"item":{"contentid":"123"}}}}}
                """), "areaBasedList2");
        assertEquals(1, page.total());
        assertEquals("123", page.items().get(0).path("contentid").asText());
        assertThrows(IllegalStateException.class, () -> TourApiClient.parse(
                json.readTree("""
                        {"response":{"header":{"resultCode":"22"}}}
                        """), "areaBasedList2"));
    }

    @Test
    void mapsRegionAndCoordinatesAndCountsInsertUpdateAndInvalidRow() {
        TourApiClient client = mock(TourApiClient.class);
        TourImportMapper mapper = mock(TourImportMapper.class);
        TransactionTemplate transaction = mock(TransactionTemplate.class);
        when(transaction.execute(any())).thenAnswer(call ->
                call.<TransactionCallback<Boolean>>getArgument(0).doInTransaction(null));
        when(client.regions(null)).thenReturn(List.of(json.readTree("""
                {"code":"2600000000","name":"부산광역시"}
                """), json.readTree("""
                {"code":"unexpected","name":"알 수 없는 코드"}
                """)));
        when(client.regions("26")).thenReturn(List.of(json.readTree("""
                {"code":"26380","name":"사하구"}
                """)));
        JsonNode item = json.readTree("""
                {"contentid":"123","contenttypeid":"12","title":"감천문화마을","lDongRegnCd":"26",
                 "lDongSignguCd":"380","mapx":"129.0100","mapy":"35.0900",
                 "modifiedtime":"20250101090000","firstimage":"https://example.org/image.jpg"}
                """);
        var data = new TourApiClient.Page(4, List.of(item, json.readTree("{}"), item));
        when(client.attractions("26", 12, 1, 3)).thenReturn(data);
        when(mapper.findRegionId("26")).thenReturn(1L);
        when(mapper.findRegionId("26380")).thenReturn(2L);
        when(mapper.lockAttractionId(123L)).thenReturn(null, 3L);

        var result = new TourImportService(client, mapper, transaction).importPage("26", 12, 1, 3);

        assertEquals(new TourImportService.Result(4, 3, 1, 1, 1, true), result);
        verify(mapper, times(2)).upsertRegion("26380", "사하구", 1L);
        verify(mapper).insert(argThat(row -> row.latitude().toPlainString().equals("35.0900")
                && row.longitude().toPlainString().equals("129.0100")), eq(2L));
        verify(mapper).update(any(), eq(2L));
    }

    @Test
    void importsSejongDirectlyUnderItsStandaloneRegionCode() {
        TourApiClient client = mock(TourApiClient.class);
        TourImportMapper mapper = mock(TourImportMapper.class);
        TransactionTemplate transaction = mock(TransactionTemplate.class);
        when(transaction.execute(any())).thenAnswer(call ->
                call.<TransactionCallback<Boolean>>getArgument(0).doInTransaction(null));
        when(client.regions(null)).thenReturn(List.of(json.readTree("""
                {"code":"36110","name":"세종특별자치시"}
                """)));
        var item = json.readTree("""
                {"contentid":"123","contenttypeid":"12","title":"세종호수공원","lDongRegnCd":"36110",
                 "lDongSignguCd":"36110","mapx":"127.27","mapy":"36.50"}
                """);
        when(client.attractions("36110", null, 1, 100)).thenReturn(new TourApiClient.Page(1, List.of(item)));
        when(mapper.findRegionId("36110")).thenReturn(36L);
        when(mapper.lockAttractionId(123L)).thenReturn(null);

        var result = new TourImportService(client, mapper, transaction).importPage("36110", null, 1, 100);

        assertEquals(new TourImportService.Result(1, 1, 1, 0, 0, false), result);
        verify(client, never()).regions("36110");
        verify(mapper).upsertRegion("36110", "세종특별자치시", null);
        verify(mapper).insert(argThat(row -> row.districtCode().isEmpty()), eq(36L));
    }

    @Test
    void importsAllProvincesAndReusesDistrictsAcrossPages() {
        TourApiClient client = mock(TourApiClient.class);
        when(client.regions(null)).thenReturn(List.of(
                json.readTree("{\"code\":11,\"name\":\"서울\"}"),
                json.readTree("{\"code\":26,\"name\":\"부산\"}")));
        JsonNode invalid = json.readTree("{}");
        when(client.attractions("11", null, 1, 1)).thenReturn(new TourApiClient.Page(2, List.of(invalid)));
        when(client.attractions("11", null, 2, 1)).thenReturn(new TourApiClient.Page(2, List.of(invalid)));
        when(client.attractions("26", null, 1, 1)).thenReturn(new TourApiClient.Page(0, List.of()));

        var service = new TourImportService(client, mock(TourImportMapper.class), mock(TransactionTemplate.class));
        assertEquals(2, service.importAll(null, 1));
        verify(client).regions(null);
        verify(client).regions("11");
        verify(client).regions("26");
        verify(client, never()).attractions("11", null, 3, 1);
        verify(client, never()).attractions("26", null, 2, 1);
    }

    @Test
    void startsImportContextAndLoadsMapperWithoutCallingTourApi() {
        try (var context = new SpringApplicationBuilder(TourImportCommand.ImportConfiguration.class)
                .web(WebApplicationType.NONE).run()) {
            var configuration = context.getBean(SqlSessionFactory.class).getConfiguration();
            assertTrue(configuration.hasStatement(TourImportMapper.class.getName() + ".insert"));
            assertTrue(configuration.hasStatement(TourImportMapper.class.getName() + ".addImageIfMissing"));
        }
    }
}
