# Wholesale Customer Credit Management

- **Entities**: `CustomerCreditAccount` and `CustomerCreditCommitment`.
- **Services**: `CreditManagementService` (`configureCredit`), `CheckoutService`, `OrderService`, and `PaymentDueReminderScheduler`.
- **Rules**:
  - Wholesale credit is disabled by default (`creditEnabled = false`, `creditStatus = NOT_APPROVED`).
  - Only authorized admins holding `PERM_APPROVE_CUSTOMER_CREDIT` can activate credit limits, credit periods (`creditPeriodDays`), grace days, and overdue-block policies (`PUT /api/v1/admin/credit/customers/{customerId}`).
  - Available credit is dynamically computed on pessimistic row locks (`findByCustomerIdForUpdate`) as:
    `creditLimit - outstandingReceivables - pendingCreditCommitments`.
  - Placing a `CREDIT` order creates a `RESERVED` `CustomerCreditCommitment`. Cancelling/rejecting/expiring releases it; reaching `DELIVERED` transitions it to `RECOGNIZED` and posts a `DEBIT` invoice ledger entry without double-counting.
  - Scheduled `PaymentDueReminderScheduler` sends daily idempotent `PAYMENT_DUE_REMINDER` and `PAYMENT_OVERDUE` notifications tracked via `payment_due_reminders`.
