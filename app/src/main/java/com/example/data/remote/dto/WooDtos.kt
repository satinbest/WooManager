package com.example.data.remote.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class AddressDto(
    @Json(name = "first_name") val firstName: String? = null,
    @Json(name = "last_name") val lastName: String? = null,
    val company: String? = null,
    @Json(name = "address_1") val address1: String? = null,
    @Json(name = "address_2") val address2: String? = null,
    val city: String? = null,
    val state: String? = null,
    val postcode: String? = null,
    val country: String? = null,
    val email: String? = null,
    val phone: String? = null,
)

@JsonClass(generateAdapter = true)
data class LineItemImageDto(
    val src: String? = null,
)

@JsonClass(generateAdapter = true)
data class OrderLineItemDto(
    val id: Long? = null,
    val name: String? = null,
    @Json(name = "product_id") val productId: Long? = null,
    @Json(name = "variation_id") val variationId: Long? = null,
    val quantity: Int? = null,
    val subtotal: String? = null,
    val total: String? = null,
    val sku: String? = null,
    val price: Any? = null,
    val image: LineItemImageDto? = null,
)

@JsonClass(generateAdapter = true)
data class OrderRefundRefDto(
    val id: Long? = null,
    val reason: String? = null,
    val total: String? = null,
)

@JsonClass(generateAdapter = true)
data class ShippingLineDto(
    @Json(name = "method_title") val methodTitle: String? = null,
    @Json(name = "method_id") val methodId: String? = null,
    val total: String? = null,
)

@JsonClass(generateAdapter = true)
data class MetaDataDto(
    val id: Long? = null,
    val key: String? = null,
    val value: Any? = null,
)

@JsonClass(generateAdapter = true)
data class OrderDto(
    val id: Long,
    val number: String? = null,
    val status: String? = null,
    val currency: String? = null,
    @Json(name = "date_created") val dateCreated: String? = null,
    @Json(name = "date_created_gmt") val dateCreatedGmt: String? = null,
    @Json(name = "date_modified") val dateModified: String? = null,
    val total: String? = null,
    @Json(name = "discount_total") val discountTotal: String? = null,
    @Json(name = "shipping_total") val shippingTotal: String? = null,
    @Json(name = "total_tax") val totalTax: String? = null,
    @Json(name = "customer_id") val customerId: Long? = null,
    val billing: AddressDto? = null,
    val shipping: AddressDto? = null,
    @Json(name = "payment_method") val paymentMethod: String? = null,
    @Json(name = "payment_method_title") val paymentMethodTitle: String? = null,
    @Json(name = "shipping_lines") val shippingLines: List<ShippingLineDto>? = null,
    @Json(name = "customer_note") val customerNote: String? = null,
    @Json(name = "line_items") val lineItems: List<OrderLineItemDto>? = null,
    val refunds: List<OrderRefundRefDto>? = null,
    @Json(name = "meta_data") val metaData: List<MetaDataDto>? = null,
)

@JsonClass(generateAdapter = true)
data class OrderNoteDto(
    val id: Long,
    val author: String? = null,
    val note: String? = null,
    @Json(name = "date_created") val dateCreated: String? = null,
    @Json(name = "customer_note") val customerNote: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class ProductImageDto(
    val id: Long? = null,
    val src: String? = null,
    val name: String? = null,
    val alt: String? = null,
)

@JsonClass(generateAdapter = true)
data class ProductCategoryDto(
    val id: Long,
    val name: String? = null,
    val slug: String? = null,
    val parent: Long? = null,
    val count: Int? = null,
    val description: String? = null,
)

@JsonClass(generateAdapter = true)
data class ProductTagDto(
    val id: Long,
    val name: String? = null,
    val slug: String? = null,
    val count: Int? = null,
)

@JsonClass(generateAdapter = true)
data class ProductAttributeDto(
    val id: Long? = null,
    val name: String? = null,
    val option: String? = null,
    val options: List<String>? = null,
    val visible: Boolean? = null,
    val variation: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class DimensionsDto(
    val length: String? = null,
    val width: String? = null,
    val height: String? = null,
)

@JsonClass(generateAdapter = true)
data class ProductVariationDto(
    val id: Long,
    val sku: String? = null,
    val price: String? = null,
    @Json(name = "regular_price") val regularPrice: String? = null,
    @Json(name = "sale_price") val salePrice: String? = null,
    @Json(name = "manage_stock") val manageStock: Boolean? = null,
    @Json(name = "stock_quantity") val stockQuantity: Int? = null,
    @Json(name = "stock_status") val stockStatus: String? = null,
    val image: ProductImageDto? = null,
    val attributes: List<ProductAttributeDto>? = null,
)

@JsonClass(generateAdapter = true)
data class ProductDto(
    val id: Long,
    val name: String? = null,
    val slug: String? = null,
    val type: String? = null,
    val status: String? = null,
    val sku: String? = null,
    val price: String? = null,
    @Json(name = "regular_price") val regularPrice: String? = null,
    @Json(name = "sale_price") val salePrice: String? = null,
    @Json(name = "date_on_sale_from") val dateOnSaleFrom: String? = null,
    @Json(name = "date_on_sale_to") val dateOnSaleTo: String? = null,
    val description: String? = null,
    @Json(name = "short_description") val shortDescription: String? = null,
    @Json(name = "manage_stock") val manageStock: Boolean? = null,
    @Json(name = "stock_quantity") val stockQuantity: Int? = null,
    @Json(name = "stock_status") val stockStatus: String? = null,
    val backorders: String? = null,
    val weight: String? = null,
    val dimensions: DimensionsDto? = null,
    val virtual: Boolean? = null,
    val downloadable: Boolean? = null,
    @Json(name = "external_url") val externalUrl: String? = null,
    @Json(name = "button_text") val buttonText: String? = null,
    @Json(name = "total_sales") val totalSales: Int? = null,
    @Json(name = "average_rating") val averageRating: String? = null,
    @Json(name = "rating_count") val ratingCount: Int? = null,
    val images: List<ProductImageDto>? = null,
    val categories: List<ProductCategoryDto>? = null,
    val tags: List<ProductTagDto>? = null,
    val attributes: List<ProductAttributeDto>? = null,
    val variations: List<Long>? = null,
    @Json(name = "upsell_ids") val upsellIds: List<Long>? = null,
    @Json(name = "cross_sell_ids") val crossSellIds: List<Long>? = null,
    @Json(name = "date_modified") val dateModified: String? = null,
)

@JsonClass(generateAdapter = true)
data class CustomerDto(
    val id: Long,
    val email: String? = null,
    @Json(name = "first_name") val firstName: String? = null,
    @Json(name = "last_name") val lastName: String? = null,
    val username: String? = null,
    val billing: AddressDto? = null,
    val shipping: AddressDto? = null,
    @Json(name = "orders_count") val ordersCount: Int? = null,
    @Json(name = "total_spent") val totalSpent: String? = null,
    @Json(name = "date_created") val dateCreated: String? = null,
    @Json(name = "avatar_url") val avatarUrl: String? = null,
)

@JsonClass(generateAdapter = true)
data class CouponDto(
    val id: Long,
    val code: String? = null,
    val amount: String? = null,
    @Json(name = "discount_type") val discountType: String? = null,
    val description: String? = null,
    @Json(name = "date_expires") val dateExpires: String? = null,
    @Json(name = "usage_count") val usageCount: Int? = null,
    @Json(name = "usage_limit") val usageLimit: Int? = null,
    @Json(name = "usage_limit_per_user") val usageLimitPerUser: Int? = null,
    @Json(name = "minimum_amount") val minimumAmount: String? = null,
    @Json(name = "maximum_amount") val maximumAmount: String? = null,
    @Json(name = "product_ids") val productIds: List<Long>? = null,
    @Json(name = "product_categories") val productCategories: List<Long>? = null,
    @Json(name = "free_shipping") val freeShipping: Boolean? = null,
    @Json(name = "individual_use") val individualUse: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class ProductReviewDto(
    val id: Long,
    @Json(name = "product_id") val productId: Long? = null,
    @Json(name = "product_name") val productName: String? = null,
    val reviewer: String? = null,
    @Json(name = "reviewer_email") val reviewerEmail: String? = null,
    val review: String? = null,
    val rating: Int? = null,
    val status: String? = null,
    @Json(name = "date_created") val dateCreated: String? = null,
)

@JsonClass(generateAdapter = true)
data class ShippingClassDto(
    val id: Long,
    val name: String? = null,
    val slug: String? = null,
    val description: String? = null,
    val count: Int? = null,
)

@JsonClass(generateAdapter = true)
data class ReportTotalItemDto(
    val slug: String? = null,
    val name: String? = null,
    val total: Int? = null,
)

@JsonClass(generateAdapter = true)
data class SalesReportDto(
    @Json(name = "total_sales") val totalSales: String? = null,
    @Json(name = "net_sales") val netSales: String? = null,
    @Json(name = "average_sales") val averageSales: String? = null,
    @Json(name = "total_orders") val totalOrders: Int? = null,
    @Json(name = "total_tax") val totalTax: String? = null,
    @Json(name = "total_shipping") val totalShipping: String? = null,
    @Json(name = "total_refunds") val totalRefunds: Int? = null,
    @Json(name = "total_discount") val totalDiscount: String? = null,
    val totals: Map<String, SalesDayTotalDto>? = null,
)

@JsonClass(generateAdapter = true)
data class SalesDayTotalDto(
    val sales: String? = null,
    val orders: Int? = null,
    val tax: String? = null,
    val shipping: String? = null,
    val discount: String? = null,
)

@JsonClass(generateAdapter = true)
data class TopSellerDto(
    val title: String? = null,
    @Json(name = "product_id") val productId: Long? = null,
    val quantity: Int? = null,
)

@JsonClass(generateAdapter = true)
data class SettingOptionDto(
    val id: String? = null,
    val value: Any? = null,
)

@JsonClass(generateAdapter = true)
data class SystemStatusEnvironmentDto(
    val version: String? = null,
    @Json(name = "wp_version") val wpVersion: String? = null,
    @Json(name = "php_version") val phpVersion: String? = null,
    @Json(name = "server_info") val serverInfo: String? = null,
    @Json(name = "wp_memory_limit") val wpMemoryLimit: Long? = null,
    @Json(name = "default_timezone") val defaultTimezone: String? = null,
)

@JsonClass(generateAdapter = true)
data class SystemStatusDto(
    val environment: SystemStatusEnvironmentDto? = null,
)

@JsonClass(generateAdapter = true)
data class WpMediaResponseDto(
    val id: Long,
    @Json(name = "source_url") val sourceUrl: String? = null,
)
