package smoke;

import io.github.pasze888.kcptransport.kcp.DatagramFact;
import io.github.pasze888.kcptransport.kcp.SessionAction;
import io.github.pasze888.kcptransport.kcp.SessionRouting;
import java.util.Arrays;
import java.util.List;

/** Exercises the session decision table without UDP or Netty channels (issue #24). */
public final class PolicySmoke {

    private static final int CONV = 0x11111111;
    private static final int NEW_CONV = 0x22222222;

    public static void main(String[] args) {
        assertPlan("unknown peer, short header",
                fact(false, 0, 0, false, 0, false),
                drop(SessionAction.Drop.Reason.NotFirstSegmentFromUnknownPeer));
        assertPlan("unknown peer, non-first segment",
                fact(true, CONV, 1, false, 0, false),
                drop(SessionAction.Drop.Reason.NotFirstSegmentFromUnknownPeer));
        assertPlan("unknown peer, first segment",
                fact(true, CONV, 0, false, 0, false),
                new SessionAction.Create(CONV), new SessionAction.Feed());
        assertPlan("known peer, closing session",
                fact(true, CONV, 0, true, CONV, false),
                drop(SessionAction.Drop.Reason.SessionClosing));
        assertPlan("known active peer, short header",
                fact(false, 0, 0, true, CONV, true),
                new SessionAction.Feed());
        assertPlan("known active peer, own conv",
                fact(true, CONV, 7, true, CONV, true),
                new SessionAction.Feed());
        assertPlan("known active peer, foreign conv non-first segment",
                fact(true, NEW_CONV, 7, true, CONV, true),
                drop(SessionAction.Drop.Reason.NotFirstSegmentWithForeignConv));
        assertPlan("known active peer, foreign conv first segment creates before closing",
                fact(true, NEW_CONV, 0, true, CONV, true),
                new SessionAction.Create(NEW_CONV), new SessionAction.CloseStale(),
                new SessionAction.Feed());
        System.out.println("[policy] PASS: all 8 decision rows and the create/close/feed action order");
    }

    private static DatagramFact fact(boolean completeHeader, int conv, int sn,
            boolean knownAddress, int sessionConv, boolean sessionActive) {
        return new DatagramFact(completeHeader, conv, sn, knownAddress, sessionConv, sessionActive);
    }

    private static SessionAction.Drop drop(SessionAction.Drop.Reason reason) {
        return new SessionAction.Drop(reason);
    }

    private static void assertPlan(String scenario, DatagramFact fact, SessionAction... expected) {
        List<SessionAction> actual = SessionRouting.plan(fact);
        List<SessionAction> wanted = Arrays.asList(expected);
        if (!wanted.equals(actual)) {
            throw new AssertionError("FAIL: " + scenario + ": expected " + wanted + ", got " + actual);
        }
    }

    private PolicySmoke() {
    }
}
