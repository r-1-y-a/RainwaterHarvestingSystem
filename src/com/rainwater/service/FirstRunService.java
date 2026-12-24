package com.rainwater.service;

import com.rainwater.dao.AppStateDao;

/**
 * Decides whether this is the first launch on an EMPTY database and, if so, runs a set-up action
 * (the demo data) exactly once.
 *
 * Marker: SQLite's user_version. 0 = first-run check not done yet, 1 = done.
 * Everything (the demo data and the marker) is saved in ONE transaction, so a failure or an
 * interruption leaves the database untouched and the next launch simply tries again.
 */
public class FirstRunService {

    private static final int FIRST_RUN_DONE = 1;

    /** What initializeOnce() did. */
    public enum Outcome {
        /** Database was empty and new: the action ran and its data was saved. */
        SEEDED,
        /** The database already contained user data: nothing was added, first run marked as done. */
        SKIPPED_EXISTING_DATA,
        /** The first-run check was done on an earlier launch: nothing to do. */
        ALREADY_DONE
    }

    /** The set-up work. It may call any service; everything it does is saved together. */
    public interface SetupAction {
        void run() throws ServiceException;
    }

    private final AppStateDao state = new AppStateDao();

    /** Runs the action once per database, only when the database has no data. Never deletes anything. */
    public Outcome initializeOnce(SetupAction action) throws ServiceException {
        return Db.atomically(c -> {
            if (state.getUserVersion(c) >= FIRST_RUN_DONE) {
                return Outcome.ALREADY_DONE;
            }
            Outcome outcome;
            if (state.hasAnyData(c)) {
                outcome = Outcome.SKIPPED_EXISTING_DATA;
            } else {
                action.run();
                outcome = Outcome.SEEDED;
            }
            state.setUserVersion(c, FIRST_RUN_DONE);
            return outcome;
        });
    }

    /** Runs the action as one all-or-nothing transaction (no first-run check). */
    public void runAtomically(SetupAction action) throws ServiceException {
        Db.atomically(c -> {
            action.run();
            return null;
        });
    }
}
