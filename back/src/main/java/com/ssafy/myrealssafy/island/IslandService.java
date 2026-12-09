package com.ssafy.myrealssafy.island;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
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
            throw missingIsland();
        }
        // 로그인 회원이 소유한 섬의 배치만 조회한다.
        var placements = mapper.findPlacements(memberId, island.islandId());
        var visibility = island.isPublic() ? Visibility.PUBLIC : Visibility.PRIVATE;
        return new Detail(island.islandId(), island.name(), island.description(), island.width(), island.height(),
                island.theme(), visibility, island.version(), placements);
    }

    @Transactional
    public SavedPlacements savePlacements(long memberId, PlacementSaveRequest request) {
        var island = mapper.lockOwned(memberId);
        if (island == null) throw missingIsland();
        if (island.version() != request.expectedVersion()) throw versionConflict();

        var placements = request.placements();
        validatePlacements(memberId, island, placements);

        // 전체 검증이 끝난 뒤 배치만 교체하고, 변경과 버전 갱신을 함께 커밋한다.
        mapper.deletePlacements(memberId, island.islandId());
        if (!placements.isEmpty() && mapper.insertPlacements(memberId, island.islandId(), placements) != placements.size()) {
            throw new IllegalStateException("여행섬 배치를 모두 저장하지 못했습니다.");
        }
        if (mapper.bumpVersion(memberId, island.islandId(), island.version()) != 1) throw versionConflict();
        return new SavedPlacements(island.islandId(), island.version() + 1, placements.size(),
                mapper.findUpdatedAt(memberId, island.islandId()));
    }

    private void validatePlacements(long memberId, IslandMapper.Island island, List<PlacementSaveRequest.Item> placements) {
        if (placements.isEmpty()) return;
        var ids = new HashSet<Long>();
        for (var placement : placements) {
            if (!ids.add(placement.memberObjectId())) {
                throw invalidPlacement("DUPLICATE_PLACEMENT", "같은 오브젝트를 두 번 배치할 수 없습니다.");
            }
        }
        var sizes = mapper.findOwnedSizes(memberId, ids).stream()
                .collect(Collectors.toMap(IslandMapper.ObjectSize::memberObjectId, Function.identity()));
        if (sizes.size() != ids.size()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "OBJECT_NOT_OWNED", "본인이 보유한 오브젝트만 배치할 수 있습니다.");
        }

        var occupied = new ArrayList<Area>();
        for (var placement : placements) {
            var size = sizes.get(placement.memberObjectId());
            int rotation = placement.rotation();
            if ((rotation != 0 && rotation != 90 && rotation != 180 && rotation != 270)
                    || (rotation != 0 && !size.rotatable())) {
                throw invalidPlacement("INVALID_ROTATION", "오브젝트에 허용되지 않는 회전입니다.");
            }
            var area = occupiedArea(placement, size);
            if (area.x() < 0 || area.y() < 0 || area.right() > island.width() || area.bottom() > island.height()) {
                throw invalidPlacement("OBJECT_OUT_OF_BOUNDS", "여행섬 영역 밖에 오브젝트를 배치할 수 없습니다.");
            }
            if (occupied.stream().anyMatch(area::overlaps)) {
                throw invalidPlacement("OBJECT_COLLISION", "오브젝트의 점유 영역이 겹칩니다.");
            }
            occupied.add(area);
        }
    }

    private static Area occupiedArea(PlacementSaveRequest.Item placement, IslandMapper.ObjectSize size) {
        boolean swapped = placement.rotation() == 90 || placement.rotation() == 270;
        long x = placement.gridX();
        long y = placement.gridY();
        return new Area(x, y, x + (swapped ? size.height() : size.width()), y + (swapped ? size.width() : size.height()));
    }

    private record Area(long x, long y, long right, long bottom) {
        boolean overlaps(Area other) {
            return x < other.right && other.x < right && y < other.bottom && other.y < bottom;
        }
    }

    private static ApiException missingIsland() {
        return new ApiException(HttpStatus.NOT_FOUND, "ISLAND_NOT_FOUND", "여행섬을 찾을 수 없습니다.");
    }

    private static ApiException versionConflict() {
        return new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT", "여행섬이 변경되었습니다. 최신 정보를 확인해 주세요.");
    }

    private static ApiException invalidPlacement(String code, String message) {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, code, message);
    }

    record SavedPlacements(long islandId, int version, int placementCount, Instant updatedAt) {}

    enum Visibility { PRIVATE, PUBLIC }

    record Detail(long islandId, String name, String description, int width, int height, String theme,
                  Visibility visibility, int version, List<IslandMapper.Placement> placements) {}
}
