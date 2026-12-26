package com.foodbridge.service;

import org.springframework.stereotype.Component;

/**
 * A test seam. In production it does nothing. A test installs an action that runs after an approval has passed
 * its checks and before it writes, so the test can make two approvals pass their checks before either one writes.
 */
@Component
public class ApprovalHook {

    private static final Runnable NOTHING = () -> { };

    private volatile Runnable afterCheck = NOTHING;

    /** Called by the approval code between the check and the write. */
    public void afterCheck() {
        afterCheck.run();
    }

    /** For tests only. */
    public void install(Runnable action) {
        this.afterCheck = action;
    }

    /** For tests only. */
    public void reset() {
        this.afterCheck = NOTHING;
    }
}
