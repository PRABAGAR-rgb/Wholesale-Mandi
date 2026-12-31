# Phase 8 Delivery Operations & Dispatch Guide

## Delivery Partner Fleet Management
- Operational attributes stored on `delivery_partner_profiles`: `availability_status` (`AVAILABLE`, `BUSY`, `ON_DELIVERY`, `OFFLINE`, `ON_LEAVE`), `service_area`, `max_capacity_kg`, `is_active`.
- Only `APPROVED` and `active=true` delivery partners can be assigned shipments, and order package weight (`orders.total_weight_kg`) is checked against `max_capacity_kg`.

## Dynamic Delivery Charge Calculation (`DeliveryChargeService`)
`POST /api/v1/delivery/calculate-charge` evaluates:
- `base_delivery_charge` + (`totalWeightKg * per_kg_charge`) + (`distanceKm * per_km_charge`).
- Free delivery threshold override when wholesale subtotal exceeds `free_delivery_threshold`.
- Authorized manual admin fee overrides when supplied.

## Live Location Tracking & Mapping
- Partners share GPS coordinates explicitly via browser `navigator.geolocation` on `DeliveryDetails.jsx` (`POST /api/v1/delivery-partner/deliveries/{id}/location`), capped cleanly by `app.delivery.max-location-history-per-delivery`.
- Customers track their order (`GET /api/v1/orders/{orderNumber}/track`) via React-Leaflet OpenStreetMap visualization (`/orders/:orderNumber/track`).
