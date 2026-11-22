package io.github.pasze888.kcptransport.kcp;

/**
 * The parsed facts needed to route one datagram. Values that are absent from a short header or an
 * unknown address are ignored by {@link SessionRouting}.
 */
public record DatagramFact(
        boolean completeHeader,
        int conv,
        int sn,
        boolean knownAddress,
        int sessionConv,
        boolean sessionActive) {
}
