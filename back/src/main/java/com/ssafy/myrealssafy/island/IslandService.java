package com.ssafy.myrealssafy.island;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class IslandService {
    private final IslandMapper mapper;

    IslandService(IslandMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public Detail getMine(long memberId) {
        var island = mapper.findOwned(memberId);
        if (island == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "ISLAND_NOT_FOUND", "여행섬을 찾을 수 없습니다.");
        }
        // 로그인 회원이 소유한 섬의 배치만 조회한다.
        var placements = mapper.findPlacements(memberId, island.islandId());
        var visibility = island.isPublic() ? Visibility.PUBLIC : Visibility.PRIVATE;
        return new Detail(island.islandId(), island.name(), island.description(), island.width(), island.height(),
                island.theme(), visibility, island.version(), placements);
    }

    enum Visibility { PRIVATE, PUBLIC }

    record Detail(long islandId, String name, String description, int width, int height, String theme,
                  Visibility visibility, int version, List<IslandMapper.Placement> placements) {}
}
