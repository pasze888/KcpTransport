package io.github.pasze888.kcptransport.kcp;

import java.util.List;

/** Pure session decision policy; the UDP socket parses facts and executes the ordered plan. */
public final class SessionRouting {

    public static List<SessionAction> plan(DatagramFact fact) {
        if (!fact.knownAddress()) {
            if (!fact.completeHeader() || fact.sn() != 0) {
                return drop(SessionAction.Drop.Reason.NotFirstSegmentFromUnknownPeer);
            }
            return List.of(new SessionAction.Create(fact.conv()), new SessionAction.Feed());
        }
        if (!fact.sessionActive()) {
            return drop(SessionAction.Drop.Reason.SessionClosing);
        }
        if (!fact.completeHeader() || fact.conv() == fact.sessionConv()) {
            return List.of(new SessionAction.Feed());
        }
        if (fact.sn() != 0) {
            return drop(SessionAction.Drop.Reason.NotFirstSegmentWithForeignConv);
        }
        return List.of(new SessionAction.Create(fact.conv()), new SessionAction.CloseStale(),
                new SessionAction.Feed());
    }

    private static List<SessionAction> drop(SessionAction.Drop.Reason reason) {
        return List.of(new SessionAction.Drop(reason));
    }

    private SessionRouting() {
    }
}
