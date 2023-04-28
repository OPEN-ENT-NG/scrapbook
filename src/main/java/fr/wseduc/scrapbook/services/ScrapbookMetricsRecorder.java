package fr.wseduc.scrapbook.services;

public interface ScrapbookMetricsRecorder {

    /**
     * An end modification was executed on an expired lock.
     */
    void onEndModificationAfterLockExpired();

    /**
     * A keep-alive request was made on a lock that had already expired.
     */
    void onKeepAliveOnExpiredLock();

    /**
     * A keep-alive request is requested by the owner of an unexpired lock.
     */
    void onKeepAlive();

    /**
     * A user was given a lock on an already locked page but the existing lock was expired.
     */
    void onLockAutoRelease();

    /**
     * The lock of a page is remove.
     * @param lockLifeSpan The time (in milliseconds) that the lock lived
     */
    void onRemoveLock(long lockLifeSpan);

    /**
     * A user tried to get a lock on a page but the page was already locked by someone else.
     */
    void onLockDenied();

    /**
     * An inconsistency between read database and write database was found.
     */
    void onDataInconsistency();

    /** Implementation that does nothing.*/
    class NoopRecorder implements ScrapbookMetricsRecorder {

        @Override
        public void onEndModificationAfterLockExpired() {

        }

        @Override
        public void onKeepAliveOnExpiredLock() {

        }

        @Override
        public void onKeepAlive() {

        }

        @Override
        public void onLockAutoRelease() {

        }

        @Override
        public void onRemoveLock(long lockLifeSpan) {

        }

        @Override
        public void onLockDenied() {

        }

        @Override
        public void onDataInconsistency() {

        }
    }
}
