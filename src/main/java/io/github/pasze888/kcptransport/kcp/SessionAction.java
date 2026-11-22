package io.github.pasze888.kcptransport.kcp;

import java.util.Objects;

/** A side effect ordered by {@link SessionRouting}; implementations contain only data. */
public sealed interface SessionAction {

    record Feed() implements SessionAction {
    }

    record Drop(Reason reason) implements SessionAction {
        public Drop {
            Objects.requireNonNull(reason);
        }

        public enum Reason {
            NotFirstSegmentFromUnknownPeer,
            NotFirstSegmentWithForeignConv,
            SessionClosing
        }
    }

    record Create(int conv) implements SessionAction {
    }

    /** Closes the old session captured by the socket before it executes the plan. */
    record CloseStale() implements SessionAction {
    }
}
