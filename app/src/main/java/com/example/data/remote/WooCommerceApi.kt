package com.example.data.remote

import com.example.data.remote.dto.*
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.*

/**
 * Official WooCommerce REST API v3 endpoints (relative to https://store.com/wp-json/wc/v3/).
 */
interface WooCommerceApi {
    // Orders
    @GET("orders")
    suspend fun getOrders(
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20,
        @Query("status") status: String? = null,
        @Query("search") search: String? = null,
        @Query("after") after: String? = null,
        @Query("before") before: String? = null,
        @Query("customer") customerId: Long? = null,
        @Query("orderby") orderBy: String = "date",
        @Query("order") order: String = "desc",
    ): Response<List<OrderDto>>

    @GET("orders/{id}")
    suspend fun getOrder(@Path("id") id: Long): Response<OrderDto>

    @POST("orders")
    suspend fun createOrder(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Response<OrderDto>

    @PUT("orders/{id}")
    suspend fun updateOrder(
        @Path("id") id: Long,
        @Body payload: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<OrderDto>

    @DELETE("orders/{id}")
    suspend fun deleteOrder(
        @Path("id") id: Long,
        @Query("force") force: Boolean = true,
    ): Response<OrderDto>

    @POST("orders/batch")
    suspend fun batchUpdateOrders(
        @Body payload: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<Map<String, @JvmSuppressWildcards Any?>>

    @GET("orders/{id}/notes")
    suspend fun getOrderNotes(@Path("id") orderId: Long): Response<List<OrderNoteDto>>

    @POST("orders/{id}/notes")
    suspend fun createOrderNote(
        @Path("id") orderId: Long,
        @Body payload: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<OrderNoteDto>

    @GET("orders/{id}/refunds")
    suspend fun getOrderRefunds(@Path("id") orderId: Long): Response<List<OrderRefundRefDto>>

    @POST("orders/{id}/refunds")
    suspend fun createOrderRefund(
        @Path("id") orderId: Long,
        @Body payload: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<OrderRefundRefDto>

    // Products
    @GET("products")
    suspend fun getProducts(
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20,
        @Query("search") search: String? = null,
        @Query("sku") sku: String? = null,
        @Query("category") categoryId: Long? = null,
        @Query("status") status: String? = null,
        @Query("stock_status") stockStatus: String? = null,
        @Query("orderby") orderBy: String = "date",
        @Query("order") order: String = "desc",
    ): Response<List<ProductDto>>

    @GET("products/{id}")
    suspend fun getProduct(@Path("id") id: Long): Response<ProductDto>

    @POST("products")
    suspend fun createProduct(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Response<ProductDto>

    @PUT("products/{id}")
    suspend fun updateProduct(
        @Path("id") id: Long,
        @Body payload: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<ProductDto>

    @DELETE("products/{id}")
    suspend fun deleteProduct(
        @Path("id") id: Long,
        @Query("force") force: Boolean = true,
    ): Response<ProductDto>

    @POST("products/batch")
    suspend fun batchUpdateProducts(
        @Body payload: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<Map<String, @JvmSuppressWildcards Any?>>

    // Variations
    @GET("products/{productId}/variations")
    suspend fun getVariations(
        @Path("productId") productId: Long,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 100,
    ): Response<List<ProductVariationDto>>

    @POST("products/{productId}/variations")
    suspend fun createVariation(
        @Path("productId") productId: Long,
        @Body payload: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<ProductVariationDto>

    @PUT("products/{productId}/variations/{id}")
    suspend fun updateVariation(
        @Path("productId") productId: Long,
        @Path("id") variationId: Long,
        @Body payload: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<ProductVariationDto>

    @DELETE("products/{productId}/variations/{id}")
    suspend fun deleteVariation(
        @Path("productId") productId: Long,
        @Path("id") variationId: Long,
        @Query("force") force: Boolean = true,
    ): Response<ProductVariationDto>

    @POST("products/{productId}/variations/batch")
    suspend fun batchUpdateVariations(
        @Path("productId") productId: Long,
        @Body payload: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<Map<String, @JvmSuppressWildcards Any?>>

    // Categories, Tags, Attributes, Reviews, Shipping classes
    @GET("products/categories")
    suspend fun getCategories(
        @Query("per_page") perPage: Int = 100,
        @Query("page") page: Int = 1,
    ): Response<List<ProductCategoryDto>>

    @POST("products/categories")
    suspend fun createCategory(
        @Body payload: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<ProductCategoryDto>

    @DELETE("products/categories/{id}")
    suspend fun deleteCategory(
        @Path("id") id: Long,
        @Query("force") force: Boolean = true,
    ): Response<ProductCategoryDto>

    @GET("products/tags")
    suspend fun getTags(@Query("per_page") perPage: Int = 100): Response<List<ProductTagDto>>

    @GET("products/attributes")
    suspend fun getAttributes(): Response<List<ProductAttributeDto>>

    @GET("products/attributes/{id}/terms")
    suspend fun getAttributeTerms(@Path("id") attributeId: Long): Response<List<ProductTagDto>>

    @GET("products/reviews")
    suspend fun getReviews(
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 30,
        @Query("status") status: String? = null,
    ): Response<List<ProductReviewDto>>

    @PUT("products/reviews/{id}")
    suspend fun updateReview(
        @Path("id") id: Long,
        @Body payload: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<ProductReviewDto>

    @DELETE("products/reviews/{id}")
    suspend fun deleteReview(
        @Path("id") id: Long,
        @Query("force") force: Boolean = true,
    ): Response<ProductReviewDto>

    @GET("products/shipping_classes")
    suspend fun getShippingClasses(): Response<List<ShippingClassDto>>

    // Customers
    @GET("customers")
    suspend fun getCustomers(
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20,
        @Query("search") search: String? = null,
        @Query("orderby") orderBy: String = "registered_date",
        @Query("order") order: String = "desc",
    ): Response<List<CustomerDto>>

    @GET("customers/{id}")
    suspend fun getCustomer(@Path("id") id: Long): Response<CustomerDto>

    @POST("customers")
    suspend fun createCustomer(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Response<CustomerDto>

    @PUT("customers/{id}")
    suspend fun updateCustomer(
        @Path("id") id: Long,
        @Body payload: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<CustomerDto>

    @DELETE("customers/{id}")
    suspend fun deleteCustomer(
        @Path("id") id: Long,
        @Query("force") force: Boolean = true,
    ): Response<CustomerDto>

    // Coupons
    @GET("coupons")
    suspend fun getCoupons(
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 30,
        @Query("search") search: String? = null,
    ): Response<List<CouponDto>>

    @POST("coupons")
    suspend fun createCoupon(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Response<CouponDto>

    @PUT("coupons/{id}")
    suspend fun updateCoupon(
        @Path("id") id: Long,
        @Body payload: Map<String, @JvmSuppressWildcards Any?>,
    ): Response<CouponDto>

    @DELETE("coupons/{id}")
    suspend fun deleteCoupon(
        @Path("id") id: Long,
        @Query("force") force: Boolean = true,
    ): Response<CouponDto>

    // Reports
    @GET("reports/sales")
    suspend fun getSalesReport(
        @Query("date_min") dateMin: String? = null,
        @Query("date_max") dateMax: String? = null,
        @Query("period") period: String? = null,
    ): Response<List<SalesReportDto>>

    @GET("reports/top_sellers")
    suspend fun getTopSellers(
        @Query("date_min") dateMin: String? = null,
        @Query("date_max") dateMax: String? = null,
        @Query("period") period: String? = null,
    ): Response<List<TopSellerDto>>

    @GET("reports/orders/totals")
    suspend fun getOrderTotals(): Response<List<ReportTotalItemDto>>

    @GET("reports/products/totals")
    suspend fun getProductTotals(): Response<List<ReportTotalItemDto>>

    @GET("reports/customers/totals")
    suspend fun getCustomerTotals(): Response<List<ReportTotalItemDto>>

    // Settings & System Status
    @GET("settings/general")
    suspend fun getGeneralSettings(): Response<List<SettingOptionDto>>

    @GET("system_status")
    suspend fun getSystemStatus(): Response<SystemStatusDto>
}

interface WordPressMediaApi {
    @POST("media")
    suspend fun uploadMedia(
        @Header("Content-Disposition") contentDisposition: String,
        @Body imageBody: RequestBody,
    ): Response<WpMediaResponseDto>
}
