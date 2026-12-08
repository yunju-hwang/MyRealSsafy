package com.ssafy.myrealssafy.plan.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record ExpenseWriteRequest(@Positive Long itemId, @Size(max = 30) String category,
                                  @Size(max = 100) String title,
                                  @PositiveOrZero @Digits(integer = 13, fraction = 2) BigDecimal estimatedAmount,
                                  @PositiveOrZero @Digits(integer = 13, fraction = 2) BigDecimal actualAmount,
                                  LocalDate expenseDate, @Size(max = 500) String memo) {}
