package com.guicedee.activitymaster.payments.test;

import static org.junit.jupiter.api.Assertions.*;

import com.guicedee.activitymaster.payments.SubscriptionSettlement;
import com.guicedee.activitymaster.payments.SubscriptionSettlement.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SubscriptionSettlementTest {
    private final UUID enterprise = UUID.randomUUID();
    private final UUID party = UUID.randomUUID();
    private final Scope scope = new Scope(enterprise, "provider", "merchant", Mode.TEST);

    @Test
    void normalizesTheSameSettlementButSeparatesTwoPartialSettlementsOfOneInvoice() {
        var first = SubscriptionSettlement.confirmedCash(new Identity(scope, "part-one"), party, "invoice", "3.00", "USD")
                .orElseThrow();
        var replay = SubscriptionSettlement.confirmedCash(new Identity(scope, "part-one"), party, "invoice", "3.0", "USD")
                .orElseThrow();
        var second = SubscriptionSettlement.confirmedCash(new Identity(scope, "part-two"), party, "invoice", "2", "USD")
                .orElseThrow();
        assertEquals(first, replay);
        assertNotEquals(first.identity(), second.identity());
        assertEquals(first.invoiceReference(), second.invoiceReference());
    }

    @Test
    void sameIdentityWithDifferentTermsIsNotANewIdentityAndTestDoesNotAliasLive() {
        var id = new Identity(scope, "stable");
        var original = new CashFact(id, party, "invoice", "3", "USD");
        var changed = new CashFact(id, party, "invoice", "4", "USD");
        assertEquals(original.identity(), changed.identity());
        assertNotEquals(original, changed);
        assertNotEquals(id, new Identity(new Scope(enterprise, "provider", "merchant", Mode.LIVE), "stable"));
        assertNotEquals(id, new Identity(new Scope(enterprise, "provider", "other-merchant", Mode.TEST), "stable"));
    }

    @Test
    void zeroDoesNotManufactureCashAndInvalidMoneyFailsClosed() {
        var id = new Identity(scope, "zero");
        assertTrue(SubscriptionSettlement.confirmedCash(id, party, "invoice", "0.00", "USD").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new CashFact(id, party, "invoice", "0", "USD"));
        for (var bad : new String[] {"-1", "1e3", " NaN", "0.000000001"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> SubscriptionSettlement.confirmedCash(id, party, "invoice", bad, "USD"));
        }
        assertThrows(IllegalArgumentException.class,
                () -> SubscriptionSettlement.confirmedCash(id, party, "invoice", "1", "usd"));
        assertFalse(new CashFact(id, party, "invoice", "1", "USD").toString().contains("invoice"));
    }
}
