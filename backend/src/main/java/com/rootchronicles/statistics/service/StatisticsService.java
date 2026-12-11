package com.rootchronicles.statistics.service;

import com.rootchronicles.common.error.DomainException;
import com.rootchronicles.common.error.DomainException.Code;
import com.rootchronicles.statistics.dto.StatisticsFilter;
import com.rootchronicles.statistics.dto.StatisticsResponse;
import com.rootchronicles.statistics.dto.StatisticsResponse.MonthlyActivity;
import com.rootchronicles.statistics.repository.StatisticsReadRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static com.rootchronicles.common.filter.FilterValidation.validateDateRange;
import static com.rootchronicles.common.filter.FilterValidation.validatePositiveId;

@Service
public class StatisticsService {
    private static final int MAX_MONTHS = 120;
    private final StatisticsReadRepository statistics;

    public StatisticsService(StatisticsReadRepository statistics) {
        this.statistics = statistics;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public StatisticsResponse statistics(StatisticsFilter filter) {
        validateDateRange(filter.from(), filter.to());
        validatePositiveId(filter.mapId(), "mapId");
        validatePositiveId(filter.factionId(), "factionId");

        YearMonth from = filter.from() == null ? null : YearMonth.from(filter.from());
        YearMonth to = filter.to() == null ? null : YearMonth.from(filter.to());
        if (from != null && to != null && ChronoUnit.MONTHS.between(from, to) >= MAX_MONTHS) {
            throw new DomainException(Code.INVALID_FILTER, "to", "Selecciona un rango de hasta 120 meses.");
        }
        return new StatisticsResponse(statistics.overview(filter), statistics.factions(filter),
                fillMonths(from, to, statistics.activeMonths(filter)));
    }

    private static List<MonthlyActivity> fillMonths(YearMonth from, YearMonth to, List<MonthlyActivity> active) {
        if (active.isEmpty() && (from == null || to == null)) {
            return List.of();
        }
        YearMonth start = from == null ? active.getFirst().month() : from;
        YearMonth end = to == null ? active.getLast().month() : to;
        if (ChronoUnit.MONTHS.between(start, end) >= MAX_MONTHS) {
            start = end.minusMonths(MAX_MONTHS - 1);
        }
        var counts = active.stream().collect(Collectors.toMap(MonthlyActivity::month, MonthlyActivity::games));
        var result = new ArrayList<MonthlyActivity>();
        int months = (int) ChronoUnit.MONTHS.between(start, end) + 1;
        for (int index = 0; index < months; index++) {
            YearMonth month = start.plusMonths(index);
            result.add(new MonthlyActivity(month, counts.getOrDefault(month, 0L)));
        }
        return List.copyOf(result);
    }
}
