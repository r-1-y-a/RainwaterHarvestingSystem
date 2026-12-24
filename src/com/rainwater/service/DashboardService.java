package com.rainwater.service;

import com.rainwater.dao.ReportDao;

/** Totals for the home screen. */
public class DashboardService {

    private final ReportDao reports = new ReportDao();

    public record Summary(int buildings, int activeInstallations, double collectedLiters, double storedLiters,
                          double consumedLiters, double overflowLiters) {
    }

    public Summary getSummary() throws ServiceException {
        return Db.run(c -> new Summary(reports.countBuildings(c), reports.countActiveInstallations(c),
                reports.totalCollected(c), reports.totalStored(c), reports.totalConsumed(c),
                reports.totalOverflow(c)));
    }
}
