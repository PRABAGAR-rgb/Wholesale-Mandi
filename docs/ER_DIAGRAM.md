# FreshBulk Entity-Relationship Diagram (25 Tables)

```mermaid
erDiagram
    users ||--o{ user_roles : "has"
    roles ||--o{ user_roles : "assigned_to"
    users ||--o| customer_profiles : "has"
    users ||--o| supplier_profiles : "has"
    users ||--o| delivery_partner_profiles : "has"
    users ||--o{ addresses : "owns"
    users ||--o{ carts : "owns"
    users ||--o{ orders : "places"
    users ||--o{ reviews : "writes"
    users ||--o{ wishlists : "saves"
    users ||--o{ notifications : "receives"
    users ||--o{ inventory_movements : "performs"
    users ||--o{ price_history : "changes"
    users ||--o{ order_status_history : "updates"

    categories ||--o{ categories : "parent_of"
    categories ||--o{ products : "categorizes"
    supplier_profiles ||--o{ products : "supplies"

    products ||--o{ product_images : "has"
    products ||--o{ inventory_batches : "stocked_in"
    products ||--o{ price_history : "tracks"
    products ||--o{ bulk_pricing : "tiered_by"
    products ||--o{ cart_items : "added_to"
    products ||--o{ order_items : "ordered_in"
    products ||--o{ reviews : "reviewed_on"
    products ||--o{ wishlists : "wishlisted_in"

    inventory_batches ||--o{ inventory_movements : "audited_by"

    carts ||--o{ cart_items : "contains"

    orders ||--o{ order_items : "contains"
    supplier_profiles ||--o{ order_items : "fulfills"
    orders ||--o{ order_status_history : "logs"
    orders ||--o{ payments : "paid_via"
    orders ||--o{ deliveries : "shipped_via"
    delivery_partner_profiles ||--o{ deliveries : "delivers"
    orders ||--o| invoices : "billed_by"

    order_items ||--o| reviews : "verified_for"
```
