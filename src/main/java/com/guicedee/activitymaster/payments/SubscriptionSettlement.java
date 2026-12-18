package com.guicedee.activitymaster.payments;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Provider-neutral subscription cash facts. Only an adapter that has verified
 * final settlement may project one. Invoice state and Wallet movements are
 * neither inputs nor outputs of this contract.
 */
public final class SubscriptionSettlement {
    private SubscriptionSettlement() {}

    public enum Mode { TEST, LIVE }

    /** Provider settlement identifiers are scoped to merchant, enterprise and environment. */
    public record Scope(UUID enterprise, String provider, String merchant, Mode mode) {
        public Scope {
            Objects.requireNonNull(enterprise);
            provider = PaymentModels.identifier(provider);
            merchant = PaymentModels.identifier(merchant);
            Objects.requireNonNull(mode);
        }

        @Override
        public String toString() {
            return "SubscriptionSettlement.Scope[redacted]";
        }
    }

    public record Identity(Scope scope, String settlementReference) {
        public Identity {
            Objects.requireNonNull(scope);
            settlementReference = PaymentModels.identifier(settlementReference);
        }

        @Override
        public String toString() {
            return "SubscriptionSettlement.Identity[redacted]";
        }
    }

    /** The immutable cash payload. Same identity with different terms is a conflict, not another fact. */
    public record CashFact(Identity identity, UUID billingParty, String invoiceReference, String amount, String currency) {
        public CashFact {
            Objects.requireNonNull(identity);
            Objects.requireNonNull(billingParty);
            invoiceReference = PaymentModels.identifier(invoiceReference);
            amount = normalized(amount);
            if ("0".equals(amount)) throw new IllegalArgumentException("A cash fact requires a positive amount");
            currency = currencyCode(currency);
        }

        @Override
        public String toString() {
            return "SubscriptionSettlement.CashFact[redacted]";
        }
    }

    /**
     * A confirmed zero amount affords no cash fact. The caller maintains
     * invoice and entitlement projections separately. The storage boundary
     * must reconcile duplicate identity and conflicting terms atomically.
     */
    public static Optional<CashFact> confirmedCash(
            Identity identity, UUID billingParty, String invoiceReference, String amount, String currency) {
        Objects.requireNonNull(identity);
        Objects.requireNonNull(billingParty);
        invoiceReference = PaymentModels.identifier(invoiceReference);
        var normalized = normalized(amount);
        var code = currencyCode(currency);
        return "0".equals(normalized)
                ? Optional.empty()
                : Optional.of(new CashFact(identity, billingParty, invoiceReference, normalized, code));
    }

    private static String normalized(String amount) {
        if (amount == null || !amount.matches("[0-9]{1,30}(\\.[0-9]{1,8})?"))
            throw new IllegalArgumentException("Nonnegative decimal amount required");
        return new BigDecimal(amount).stripTrailingZeros().toPlainString();
    }

    private static String currencyCode(String currency) {
        if (currency == null || !currency.matches("[A-Z]{3}"))
            throw new IllegalArgumentException("Expected an uppercase provider currency code");
        return currency;
    }
}
