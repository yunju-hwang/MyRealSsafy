package com.ssafy.myrealssafy.hotplace;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

record HotPlaceRequest(@Size(max = 150) String title, @Size(max = 30) String category,
                       @Size(max = 500) String address,
                       @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
                       @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
                       @Size(max = 10000) String description, @Size(max = 500) String imageUrl,
                       LocalDate visitedDate, Boolean isPublic) {
    boolean empty() {
        return title == null && category == null && address == null && latitude == null && longitude == null
                && description == null && imageUrl == null && visitedDate == null && isPublic == null;
    }
}
