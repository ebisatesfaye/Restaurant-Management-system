package com.restaurant.service;

import com.restaurant.dao.StatisticsDao;
import com.restaurant.model.Statistics;

import java.sql.SQLException;

/**
 * Provides aggregate system statistics for administrator and manager dashboards.
 */
public class StatisticsService {

    private final StatisticsDao statisticsDao;

    public StatisticsService(StatisticsDao statisticsDao) {
        this.statisticsDao = statisticsDao;
    }

    public Statistics getStatistics() throws SQLException {
        return statisticsDao.getStatistics();
    }
}
