package com.ssafy.myrealssafy.plan.mapper;

import com.ssafy.myrealssafy.plan.dto.ExpenseWriteRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface TravelExpenseMapper {
    List<Expense> findAll(@Param("planId") long planId);

    Expense find(@Param("planId") long planId, @Param("expenseId") long expenseId);

    int insert(ExpenseInsert insert);

    void update(@Param("planId") long planId, @Param("expenseId") long expenseId,
                @Param("values") ExpenseWriteRequest values);

    int delete(@Param("planId") long planId, @Param("expenseId") long expenseId);

    record Expense(long expenseId, Long itemId, String category, String title, BigDecimal estimatedAmount,
                   BigDecimal actualAmount, LocalDate expenseDate, String memo) {}

    final class ExpenseInsert {
        private final long planId;
        private final ExpenseWriteRequest values;
        private Long expenseId;

        public ExpenseInsert(long planId, ExpenseWriteRequest values) {
            this.planId = planId;
            this.values = values;
        }

        public long getPlanId() { return planId; }
        public ExpenseWriteRequest getValues() { return values; }
        public Long getExpenseId() { return expenseId; }
        public void setExpenseId(Long expenseId) { this.expenseId = expenseId; }
    }
}
