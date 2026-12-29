package com.example.data.mapper

import com.example.core.common.CurrencyFormatter
import com.example.data.remote.dto.*
import com.example.domain.model.*
import java.math.BigDecimal

fun AddressDto?.toDomain(): Address = if (this == null) {
    Address()
} else {
    Address(
        firstName = firstName.orEmpty(),
        lastName = lastName.orEmpty(),
        company = company.orEmpty(),
        address1 = address1.orEmpty(),
        address2 = address2.orEmpty(),
        city = city.orEmpty(),
        state = state.orEmpty(),
        postcode = postcode.orEmpty(),
        country = country.orEmpty(),
        email = email.orEmpty(),
        phone = phone.orEmpty(),
    )
}

fun OrderDto.toDomain(): Order {
    val mappedLines = lineItems.orEmpty().map { item ->
        val priceDecimal = CurrencyFormatter.parseAmount(item.price?.toString())
        OrderLineItem(
            id = item.id ?: 0L,
            name = item.name.orEmpty(),
            productId = item.productId ?: 0L,
            variationId = item.variationId ?: 0L,
            quantity = item.quantity ?: 1,
            subtotal = CurrencyFormatter.parseAmount(item.subtotal),
            total = CurrencyFormatter.parseAmount(item.total),
            sku = item.sku.orEmpty(),
            price = priceDecimal,
            imageUrl = item.image?.src.orEmpty(),
        )
    }
    val mappedRefunds = refunds.orEmpty().map { ref ->
        OrderRefundSummary(
            id = ref.id ?: 0L,
            reason = ref.reason.orEmpty(),
            total = CurrencyFormatter.parseAmount(ref.total).abs(),
        )
    }
    val subtotalVal = mappedLines.fold(BigDecimal.ZERO) { acc, line -> acc + line.subtotal }
    val refundedSum = mappedRefunds.fold(BigDecimal.ZERO) { acc, r -> acc + r.total }
    val (trackingCode, trackingMetaId) = com.example.domain.usecase.OrderTrackingHelper.extractTrackingMeta(metaData)
    return Order(
        id = id,
        number = number ?: id.toString(),
        status = status ?: "pending",
        currency = currency ?: "IRR",
        dateCreated = dateCreated.orEmpty(),
        dateModified = dateModified.orEmpty(),
        total = CurrencyFormatter.parseAmount(total),
        subtotal = subtotalVal,
        discountTotal = CurrencyFormatter.parseAmount(discountTotal),
        shippingTotal = CurrencyFormatter.parseAmount(shippingTotal),
        totalTax = CurrencyFormatter.parseAmount(totalTax),
        customerId = customerId ?: 0L,
        billing = billing.toDomain(),
        shipping = shipping.toDomain(),
        paymentMethod = paymentMethod.orEmpty(),
        paymentMethodTitle = paymentMethodTitle.orEmpty(),
        shippingMethodTitle = shippingLines.orEmpty().firstOrNull()?.methodTitle.orEmpty(),
        customerNote = customerNote.orEmpty(),
        lineItems = mappedLines,
        refunds = mappedRefunds,
        totalRefunded = refundedSum,
        trackingCode = trackingCode,
        trackingMetaId = trackingMetaId,
    )
}

fun OrderNoteDto.toDomain(): OrderNote = OrderNote(
    id = id,
    author = author.orEmpty(),
    note = note.orEmpty(),
    dateCreated = dateCreated.orEmpty(),
    customerNote = customerNote ?: false,
)

fun ProductDto.toDomain(): Product = Product(
    id = id,
    name = name.orEmpty(),
    slug = slug.orEmpty(),
    type = type ?: "simple",
    status = status ?: "publish",
    sku = sku.orEmpty(),
    price = price.orEmpty(),
    regularPrice = regularPrice.orEmpty(),
    salePrice = salePrice.orEmpty(),
    dateOnSaleFrom = dateOnSaleFrom,
    dateOnSaleTo = dateOnSaleTo,
    description = stripSimpleHtml(description.orEmpty()),
    shortDescription = stripSimpleHtml(shortDescription.orEmpty()),
    manageStock = manageStock ?: false,
    stockQuantity = stockQuantity,
    stockStatus = stockStatus ?: "instock",
    backorders = backorders ?: "no",
    weight = weight.orEmpty(),
    length = dimensions?.length.orEmpty(),
    width = dimensions?.width.orEmpty(),
    height = dimensions?.height.orEmpty(),
    virtual = virtual ?: false,
    downloadable = downloadable ?: false,
    externalUrl = externalUrl.orEmpty(),
    buttonText = buttonText.orEmpty(),
    totalSales = totalSales ?: 0,
    averageRating = averageRating ?: "0",
    ratingCount = ratingCount ?: 0,
    images = images.orEmpty().map { ProductImage(it.id ?: 0L, it.src.orEmpty(), it.name.orEmpty(), it.alt.orEmpty()) },
    categories = categories.orEmpty().map { it.toDomain() },
    tags = tags.orEmpty().map { ProductTag(it.id, it.name.orEmpty(), it.slug.orEmpty(), it.count ?: 0) },
    attributes = attributes.orEmpty().map {
        ProductAttribute(
            id = it.id ?: 0L,
            name = it.name.orEmpty(),
            options = it.options.orEmpty(),
            visible = it.visible ?: true,
            variation = it.variation ?: false,
        )
    },
    variations = variations.orEmpty(),
    upsellIds = upsellIds.orEmpty(),
    crossSellIds = crossSellIds.orEmpty(),
    dateModified = dateModified.orEmpty(),
)

fun ProductCategoryDto.toDomain(): ProductCategory = ProductCategory(
    id = id,
    name = name.orEmpty(),
    slug = slug.orEmpty(),
    parent = parent ?: 0L,
    count = count ?: 0,
    description = stripSimpleHtml(description.orEmpty()),
)

fun ProductVariationDto.toDomain(): ProductVariation = ProductVariation(
    id = id,
    sku = sku.orEmpty(),
    price = price.orEmpty(),
    regularPrice = regularPrice.orEmpty(),
    salePrice = salePrice.orEmpty(),
    manageStock = manageStock ?: false,
    stockQuantity = stockQuantity,
    stockStatus = stockStatus ?: "instock",
    imageUrl = image?.src.orEmpty(),
    attributesSummary = attributes.orEmpty()
        .mapNotNull { attr ->
            val opt = attr.option ?: return@mapNotNull null
            if (attr.name.isNullOrBlank()) opt else "${attr.name}: $opt"
        }.joinToString(" • "),
)

fun CustomerDto.toDomain(): Customer = Customer(
    id = id,
    email = email.orEmpty(),
    firstName = firstName.orEmpty(),
    lastName = lastName.orEmpty(),
    username = username.orEmpty(),
    billing = billing.toDomain(),
    shipping = shipping.toDomain(),
    ordersCount = ordersCount ?: 0,
    totalSpent = CurrencyFormatter.parseAmount(totalSpent),
    dateCreated = dateCreated.orEmpty(),
    avatarUrl = avatarUrl.orEmpty(),
)

fun CouponDto.toDomain(): Coupon = Coupon(
    id = id,
    code = code.orEmpty(),
    amount = amount.orEmpty(),
    discountType = discountType ?: "percent",
    description = description.orEmpty(),
    dateExpires = dateExpires,
    usageCount = usageCount ?: 0,
    usageLimit = usageLimit,
    usageLimitPerUser = usageLimitPerUser,
    minimumAmount = minimumAmount.orEmpty(),
    maximumAmount = maximumAmount.orEmpty(),
    productIds = productIds.orEmpty(),
    categoryIds = productCategories.orEmpty(),
    freeShipping = freeShipping ?: false,
    individualUse = individualUse ?: false,
)

fun ProductReviewDto.toDomain(): ProductReview = ProductReview(
    id = id,
    productId = productId ?: 0L,
    productName = productName.orEmpty(),
    reviewer = reviewer.orEmpty(),
    reviewerEmail = reviewerEmail.orEmpty(),
    review = stripSimpleHtml(review.orEmpty()),
    rating = rating ?: 0,
    status = status ?: "hold",
    dateCreated = dateCreated.orEmpty(),
)

fun ShippingClassDto.toDomain(): ShippingClass = ShippingClass(
    id = id,
    name = name.orEmpty(),
    slug = slug.orEmpty(),
    description = description.orEmpty(),
    count = count ?: 0,
)

fun stripSimpleHtml(input: String): String =
    input.replace(Regex("<[^>]*>"), " ")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace(Regex("\\s+"), " ")
        .trim()
