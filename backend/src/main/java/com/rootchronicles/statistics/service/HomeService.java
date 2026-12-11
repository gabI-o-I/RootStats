package com.rootchronicles.statistics.service;

import com.rootchronicles.games.service.PublicGameService;
import com.rootchronicles.statistics.dto.HomeResponse;
import com.rootchronicles.statistics.dto.StatisticsFilter;
import com.rootchronicles.statistics.repository.StatisticsReadRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HomeService {
    private final StatisticsReadRepository overview;
    private final PublicGameService games;

    public HomeService(StatisticsReadRepository overview, PublicGameService games) {
        this.overview = overview;
        this.games = games;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public HomeResponse home() {
        return new HomeResponse(overview.overview(StatisticsFilter.ALL), games.latest());
    }
}
