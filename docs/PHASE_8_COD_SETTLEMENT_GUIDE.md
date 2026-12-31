# Phase 8 COD Collection & Batch Settlement Guide

## Partner Collection Recording (`POST /api/v1/delivery-partner/deliveries/{id}/collect-cod`)
- Restricted strictly to assigned approved delivery partners for `CASH_ON_DELIVERY` orders.
- Protected by database unique constraint `uk_cod_collections_delivery` to prevent duplicate collection records.
- Updates `deliveries.cod_collected_amount`, `payments.payment_status=PAID`, and `orders.payment_status=PAID`, and queues `COD_PAYMENT_RECEIVED` email.

## Admin Settlement Handover (`POST /api/v1/admin/cod-settlements`)
- Allocates unsettled `cod_collections` into a `CodSettlement` batch (`AWM-CODS-...`) via `cod_settlement_allocations` (`uk_csa_collection` guarantees no collection can be settled twice).
- Does **NOT** post duplicate revenue entries into the Customer Receivable Ledger, maintaining exact accounting reconciliation.
