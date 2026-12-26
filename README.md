# Payment Master

Reusable inbound payment orchestration. Consuming hosts own authentication,
merchant configuration and authorized provisioning. Wallet Master owns Arrangements,
business Events, balanced entries and movement authorization.

```mermaid
sequenceDiagram
    participant Host
    participant Payments
    participant Provider
    participant DB as ActivityMaster
    Host->>Payments: verified identity and deposit request
    Payments->>DB: authorize and persist intent
    DB-->>Payments: commit
    Payments->>Provider: idempotent checkout
    Payments->>DB: bind provider reference
    DB-->>Host: committed checkout
    Provider->>Host: signed callback
    Host->>Payments: untouched callback on configured route
    Payments->>Provider: verify final confirmed payment
    Payments->>Host: resolve current initiating identity
    Payments->>DB: authorize, wallet deposit and settlement
    DB-->>Host: commit before acknowledgement
```

The initial scope is inbound, fully confirmed payments, without currency conversion
or fee netting. Transfers and withdrawals remain Wallet Master operations. External
payouts require a reservation/recovery design; refunds, partial captures and
chargebacks need separate business workflows.

Payment Master must use the existing FSDM domains and introduce no schema or tables:

- Payment attempts are typed Events.
- Payment state, operation keys and external references use concept-scoped Event classifications.
- Initiating actors, merchants and providers use InvolvedParty relationships.
- Destination wallets and clearing arrangements use Event-to-Arrangement relationships.
- Settlement links the payment Event to Wallet Master's movement Event.

All rows and relationships retain FSDM security and the caller's stateless transaction.
Wallet Master owns the value movement. See [host integration](docs/api.md).
See [query performance](docs/query-performance.md) for reproducible PostgreSQL
statistics and access plans.
Provider installation and behavior grants are also secured, system-qualified
FSDM Events.

The service persists these rows through EntityAssist, including restricted security,
on the caller's stateless transaction. It serializes operation keys and provider
payment references with transaction-scoped advisory locks. Payment terms are
append-only through the service; settlement status derives from its movement link.

The provider-neutral host API is implemented. A consuming host must supply verified
identity, authorized merchant routing and a concrete provider adapter before activation.

## Subscription cash

A trusted provider adapter calls `IPaymentService.recordSubscriptionCash` only
after verifying a positive settlement. Supply a freshly authorized actor,
the configured payment behavior provider and a SubscriptionSettlement.CashFact
in a stateless transaction. Await commit before acknowledging success. The
returned operation UUID identifies one enterprise, gateway, merchant, mode
and settlement reference. Replays require the same immutable terms and current
row access. Distinct settlement references can share an invoice.

The Payment Master installation update provisions Subscription Cash events and
their classifications. Existing installations require that taxonomy before use.
The flow checks payment.confirm and actor scope, records the invoice reference
and creates no wallet movement. Zero-due invoices, entitlement and invoice
lifecycle remain separate. The host owns verification and merchant routing.

Run `mvn test -Dfmt.skip=true` with JDK 25, Maven 4 and Docker. PaymentIntegrationTest
uses disposable PostgreSQL for replay, partial settlement, conflicts and the
existing inbound payment suite. No external gateway credentials are needed.
