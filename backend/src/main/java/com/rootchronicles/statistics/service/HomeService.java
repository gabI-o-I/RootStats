package com.rootchronicles.statistics.service;

import com.rootchronicles.games.service.PublicGameService;
import com.rootchronicles.statistics.dto.HomeResponse;
import com.rootchronicles.statistics.repository.OverviewRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HomeService {
    private final OverviewRepository overview;
    private final PublicGameService games;

    public HomeService(OverviewRepository overview, PublicGameService games) {
        this.overview = overview;
        this.games = games;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public HomeResponse home() {
        return new HomeResponse(overview.overview(), games.latest());
    }
}
