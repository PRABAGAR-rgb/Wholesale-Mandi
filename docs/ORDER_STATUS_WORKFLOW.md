# Order Status Lifecycle & State Machine

## Allowed Order Transitions (`OrderService`)
- `PLACED` -> `CONFIRMED`, `CANCELLED`, `REJECTED`, `EXPIRED`
- `PENDING` -> `CONFIRMED`, `CANCELLED`, `REJECTED`, `EXPIRED`
- `CONFIRMED` -> `PACKED`, `READY_FOR_DISPATCH`, `DISPATCHED`, `CANCELLED`, `REJECTED`
- `PROCESSING` -> `PACKED`, `READY_FOR_DISPATCH`, `DISPATCHED`, `CANCELLED`, `REJECTED`
- `PACKED` -> `READY_FOR_DISPATCH`, `DISPATCHED`, `CANCELLED`
- `READY_FOR_DISPATCH` -> `DISPATCHED`, `CANCELLED`
- `OUT_FOR_DELIVERY` / `DISPATCHED` -> `DELIVERED`
- Terminal states (`DELIVERED`, `CANCELLED`, `REJECTED`, `EXPIRED`) permit no further status transitions.

## Allowed Supplier Fulfillment Transitions
- `PLACED` -> `CONFIRMED`, `REJECTED`
- `CONFIRMED` -> `PACKED`, `READY_FOR_DISPATCH`, `DISPATCHED`, `REJECTED`
- `PACKED` -> `READY_FOR_DISPATCH`, `DISPATCHED`
- `READY_FOR_DISPATCH` -> `DISPATCHED`
- Parent `orders.order_status` automatically recomputes across active fulfillments whenever any supplier fulfillment changes state.

## Audit History
Every status and COD payment update appends an immutable entry in `order_status_history` recording `previous_status`, `new_status`, `changed_by`, `actor_role`, `reason`, `customer_visible_message`, `remarks`, and `is_internal`.
