# WooCommerce REST API v3 Endpoints

Base URL: `https://<store-domain>/wp-json/wc/v3/`  
Authentication: **HTTP Basic Auth** header over HTTPS only.

## Orders
- `GET /orders` (pagination via `X-WP-Total`, `X-WP-TotalPages`, search, status, date, customer, sort)
- `GET /orders/{id}`
- `POST /orders`
- `PUT /orders/{id}`
- `DELETE /orders/{id}`
- `GET /orders/{id}/notes`
- `POST /orders/{id}/notes`
- `GET /orders/{id}/refunds`
- `POST /orders/{id}/refunds`

## Products & Variations
- `GET /products`, `GET /products/{id}`, `POST /products`, `PUT /products/{id}`, `DELETE /products/{id}`
- `POST /products/batch`
- `GET /products/{id}/variations`, `POST /products/{id}/variations`, `PUT /products/{id}/variations/{vid}`, `DELETE /products/{id}/variations/{vid}`
- `GET /products/categories`, `POST /products/categories`, `DELETE /products/categories/{id}`
- `GET /products/tags`, `GET /products/attributes`, `GET /products/attributes/{id}/terms`
- `GET /products/reviews`, `PUT /products/reviews/{id}`, `DELETE /products/reviews/{id}`
- `GET /products/shipping_classes`

## Customers & Coupons
- `GET /customers`, `GET /customers/{id}`, `POST /customers`, `PUT /customers/{id}`, `DELETE /customers/{id}`
- `GET /coupons`, `POST /coupons`, `PUT /coupons/{id}`, `DELETE /coupons/{id}`

## Reports, Settings & System
- `GET /reports/sales`, `GET /reports/top_sellers`, `GET /reports/orders/totals`, `GET /reports/products/totals`, `GET /reports/customers/totals`
- `GET /settings/general`
- `GET /system_status`

## Optional WordPress Media Upload
Base URL: `https://<store-domain>/wp-json/wp/v2/`  
Authentication: WordPress **Application Password** (separate from WooCommerce Consumer Key/Secret).
- `POST /media`
