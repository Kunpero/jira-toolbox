package org.example.jiratoolbox.service;

public final class KanbanDefaults {

    public static final String BASE_FILTER =
            "(project in (BNPL, DEVSCRED) or (project = UI and component = BNPL))"
                    + " and status in (Tested, Deployed, Closed)";

    private KanbanDefaults() {
    }
}
