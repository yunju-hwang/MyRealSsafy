package com.ssafy.myrealssafy.attraction.tour;

import com.ssafy.myrealssafy.attraction.mapper.TourImportMapper;
import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

public class TourImportCommand {
    public static void main(String[] args) {
        if (args.length != 4 || !args[0].matches("[0-9]{2}|36110|ALL")) {
            throw new IllegalArgumentException("시도 코드, 세종 코드 36110 또는 ALL과 페이지·건수를 확인해 주세요.");
        }
        boolean all = args[0].equals("ALL");
        Integer type = args[1].isBlank() ? null : Integer.valueOf(args[1]);
        int page = Integer.parseInt(args[2]);
        int size = Integer.parseInt(args[3]);
        if (page < 1 || size < 1 || size > 100 || type != null && !TourAttraction.TYPES.containsKey(type)) {
            throw new IllegalArgumentException("페이지는 1 이상, 수집 건수는 1~100, 유형은 TourAPI 코드를 입력해 주세요.");
        }
        if (all && page != 1) {
            throw new IllegalArgumentException("전국 수집은 첫 페이지부터 시작합니다.");
        }
        String key = System.getenv("TOUR_API_KEY");
        if (key == null || key.isBlank()) {
            throw new IllegalStateException("TOUR_API_KEY에 공공데이터포털의 Decoding 인증키를 설정해 주세요.");
        }
        try (var context = new SpringApplicationBuilder(ImportConfiguration.class)
                .web(WebApplicationType.NONE).run()) {
            TourImportService service = new TourImportService(new TourApiClient(key.strip()),
                    context.getBean(TourImportMapper.class),
                    new TransactionTemplate(context.getBean(PlatformTransactionManager.class)));
            if (all) {
                int failed = service.importAll(type, size);
                System.out.printf("전국 수집 종료 / 실패 %d건%n", failed);
                if (failed > 0) {
                    throw new IllegalStateException("일부 관광지 수집에 실패했습니다. 시도와 페이지 로그를 확인해 주세요.");
                }
                return;
            }
            TourImportService.Result result = service.importPage(args[0], type, page, size);
            System.out.printf("전체 %d건 / 이번 페이지 %d건 / 신규 %d건 / 갱신 %d건 / 실패 %d건 / 다음 페이지 %s%n",
                    result.total(), result.received(), result.inserted(), result.updated(), result.failed(),
                    result.hasNext() ? "있음" : "없음");
            if (result.failed() > 0) {
                throw new IllegalStateException("일부 관광지 수집에 실패했습니다. 같은 페이지를 다시 실행할 수 있습니다.");
            }
        }
    }

    @EnableAutoConfiguration
    @MapperScan(basePackageClasses = TourImportMapper.class, annotationClass = Mapper.class)
    static class ImportConfiguration {}
}
