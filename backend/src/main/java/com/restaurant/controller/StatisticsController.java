package com.restaurant.controller;

import com.restaurant.service.StatisticsService;
import com.restaurant.util.ApiException;
import com.restaurant.util.HttpUtil;
import com.sun.net.httpserver.HttpExchange;

/**
 * REST endpoint for administrator/manager visitor and reservation statistics (/api/statistics).
 */
public class StatisticsController extends BaseController {

    private final StatisticsService statisticsService;

    public StatisticsController(StatisticsService statisticsService) {
        this.statisticsService = statisticsService;
    }

    @Override
    protected void route(HttpExchange exchange, String method, String path) throws Exception {
        if (!"/api/statistics".equals(path)) {
            throw ApiException.notFound("Statistics endpoint not found");
        }
        if (!"GET".equals(method)) {
            methodNotAllowed(exchange);
            return;
        }
        HttpUtil.requireRole(exchange, "ADMIN", "MANAGER");
        HttpUtil.sendJson(exchange, 200, statisticsService.getStatistics());
    }
}
