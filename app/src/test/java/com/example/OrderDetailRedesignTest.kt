package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.common.AppError
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.CalendarType
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalCalendarType
import com.example.domain.model.Address
import com.example.domain.model.Order
import com.example.domain.model.OrderLineItem
import com.example.domain.model.OrderNote
import com.example.domain.model.OrderRefundSummary
import com.example.domain.model.OrderStatusOption
import com.example.domain.usecase.OrderTrackingHelper
import com.example.feature.orders.ConfirmTrackingNoteDialog
import com.example.feature.orders.OrderDetailContent
import com.example.feature.orders.TrackingSmsDialog
import com.example.ui.theme.WooManagerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1024dp-h1280dp-mdpi")
class OrderDetailRedesignTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val defaultStatuses = listOf(
        OrderStatusOption(slug = "processing", label = "Processing", count = 12),
        OrderStatusOption(slug = "completed", label = "Completed", count = 48),
        OrderStatusOption(slug = "on-hold", label = "On Hold", count = 3),
        OrderStatusOption(slug = "cancelled", label = "Cancelled", count = 1),
    )

    private fun sampleOrder(
        id: Long = 201L,
        number: String = "40201",
        status: String = "processing",
        total: String = "24500000",
        subtotal: String = "25000000",
        discountTotal: String = "1500000",
        shippingTotal: String = "800000",
        totalTax: String = "200000",
        customerId: Long = 0L,
        phone: String = "09123456789",
        email: String = "sara@example.com",
        billingAddress: String = "خیابان ولیعصر، پلاک ۴۲",
        shippingAddress: String = "میدان ونک، برج نگار، واحد ۱۲",
        customerNote: String = "لطفاً قبل از ارسال تماس بگیرید",
        trackingCode: String = "123456789012345678901234",
        lineItems: List<OrderLineItem> = listOf(
            OrderLineItem(
                id = 11L,
                name = "کفش چرم دست‌دوز تبریز",
                productId = 100L,
                variationId = 105L,
                quantity = 2,
                subtotal = BigDecimal("25000000"),
                total = BigDecimal("25000000"),
                sku = "SHOE-42-BRN",
                price = BigDecimal("12500000"),
                imageUrl = "",
            ),
        ),
        refunds: List<OrderRefundSummary> = listOf(
            OrderRefundSummary(id = 1L, reason = "کسر موجودی یک سایز", total = BigDecimal("-500000")),
        ),
        totalRefunded: String = "500000",
    ) = Order(
        id = id,
        number = number,
        status = status,
        currency = "IRR",
        dateCreated = "2026-12-28T14:22:00",
        dateModified = "2026-12-28T14:25:00",
        total = BigDecimal(total),
        subtotal = BigDecimal(subtotal),
        discountTotal = BigDecimal(discountTotal),
        shippingTotal = BigDecimal(shippingTotal),
        totalTax = BigDecimal(totalTax),
        customerId = customerId,
        billing = Address(
            firstName = "سارا",
            lastName = "محمدی",
            address1 = billingAddress,
            city = "تهران",
            phone = phone,
            email = email,
        ),
        shipping = Address(
            firstName = "سارا",
            lastName = "محمدی",
            address1 = shippingAddress,
            city = "تهران",
        ),
        paymentMethod = "zarinpal",
        paymentMethodTitle = "درگاه زرین‌پال",
        shippingMethodTitle = "پست پیشتاز",
        customerNote = customerNote,
        lineItems = lineItems,
        refunds = refunds,
        totalRefunded = BigDecimal(totalRefunded),
        trackingCode = trackingCode,
        trackingMetaId = if (trackingCode.isNotBlank()) 99L else null,
    )

    private val sampleNotes = listOf(
        OrderNote(
            id = 501L,
            author = "ادمین",
            note = "بسته‌بندی انجام شد و تحویل پیک گردید",
            dateCreated = "2026-12-28T16:10:00",
            customerNote = true,
        ),
        OrderNote(
            id = 502L,
            author = "سیستم",
            note = "رسید پرداخت توسط درگاه تایید شد",
            dateCreated = "2026-12-28T14:25:00",
            customerNote = false,
        ),
    )

    private fun renderDetail(
        order: Order? = sampleOrder(),
        notes: List<OrderNote> = sampleNotes,
        isLoading: Boolean = false,
        isFromCache: Boolean = false,
        loadError: AppError? = null,
        isOnline: Boolean = true,
        canWrite: Boolean = true,
        language: AppLanguage = AppLanguage.FA,
        darkTheme: Boolean = false,
        width: Dp = 393.dp,
        height: Dp = 900.dp,
        fontScale: Float = 1f,
        trackingInput: String = order?.trackingCode.orEmpty(),
        isSavingTracking: Boolean = false,
        noteText: String = "",
        isCustomerNote: Boolean = false,
        onBack: () -> Unit = {},
        onRetry: () -> Unit = {},
        onShare: (Order) -> Unit = {},
        onOpenInvoice: () -> Unit = {},
        onOpenRefund: () -> Unit = {},
        onRequestDelete: () -> Unit = {},
        onChangeStatus: (String) -> Unit = {},
        onDialPhone: (String) -> Unit = {},
        onQuickSmsCustomer: (Order) -> Unit = {},
        onEmailCustomer: (Order) -> Unit = {},
        onTrackingInputChange: (String) -> Unit = {},
        onSaveTracking: () -> Unit = {},
        onAddTrackingAsCustomerNote: () -> Unit = {},
        onOpenTrackingSmsDialog: () -> Unit = {},
        onCopyTracking: (String) -> Unit = {},
        onNoteTextChange: (String) -> Unit = {},
        onCustomerNoteChange: (Boolean) -> Unit = {},
        onSendNote: () -> Unit = {},
    ) {
        val isFa = language == AppLanguage.FA
        val layoutDir = if (isFa) LayoutDirection.Rtl else LayoutDirection.Ltr
        val calendarType = if (isFa) CalendarType.JALALI else CalendarType.GREGORIAN
        val strings = AppStrings.forLanguage(language)
        val statusLabels = defaultStatuses.associate { it.slug to it.label }

        composeTestRule.setContent {
            WooManagerTheme(darkTheme = darkTheme) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides layoutDir,
                    LocalAppStrings provides strings,
                    LocalCalendarType provides calendarType,
                    LocalDensity provides Density(density = 1f, fontScale = fontScale),
                ) {
                    Box(modifier = Modifier.width(width).height(height)) {
                        OrderDetailContent(
                            order = order,
                            notes = notes,
                            isLoading = isLoading,
                            isFromCache = isFromCache,
                            loadError = loadError,
                            isOnline = isOnline,
                            canWrite = canWrite,
                            orderStatuses = defaultStatuses,
                            statusLabels = statusLabels,
                            currencyFallback = "IRR",
                            convertIrrToToman = isFa,
                            language = language,
                            calendarType = calendarType,
                            zoneId = ZoneId.of("Asia/Tehran"),
                            trackingInput = trackingInput,
                            isSavingTracking = isSavingTracking,
                            noteText = noteText,
                            isCustomerNote = isCustomerNote,
                            onBack = onBack,
                            onRetry = onRetry,
                            onShare = onShare,
                            onOpenInvoice = onOpenInvoice,
                            onOpenRefund = onOpenRefund,
                            onRequestDelete = onRequestDelete,
                            onChangeStatus = onChangeStatus,
                            onDialPhone = onDialPhone,
                            onQuickSmsCustomer = onQuickSmsCustomer,
                            onEmailCustomer = onEmailCustomer,
                            onTrackingInputChange = onTrackingInputChange,
                            onSaveTracking = onSaveTracking,
                            onAddTrackingAsCustomerNote = onAddTrackingAsCustomerNote,
                            onOpenTrackingSmsDialog = onOpenTrackingSmsDialog,
                            onCopyTracking = onCopyTracking,
                            onNoteTextChange = onNoteTextChange,
                            onCustomerNoteChange = onCustomerNoteChange,
                            onSendNote = onSendNote,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun heroCardAndTopBarActions_renderAndInvokeCallbacks() {
        var backClicked = 0
        var invoiceClicked = 0
        var shareClicked = 0
        var deleteClicked = 0
        var refundClicked = 0

        renderDetail(
            order = sampleOrder(customerId = 0L),
            onBack = { backClicked++ },
            onOpenInvoice = { invoiceClicked++ },
            onShare = { shareClicked++ },
            onRequestDelete = { deleteClicked++ },
            onOpenRefund = { refundClicked++ },
        )

        composeTestRule.onNodeWithTag("order_detail_hero_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("مهمان").assertIsDisplayed()

        composeTestRule.onNodeWithTag("order_detail_back_button").performClick()
        composeTestRule.onNodeWithTag("order_detail_invoice_icon").performClick()
        composeTestRule.onNodeWithTag("order_detail_share_button").performClick()
        composeTestRule.onNodeWithTag("order_detail_delete_button").performClick()
        composeTestRule.onNodeWithTag("open_invoice_dialog_button").performClick()
        composeTestRule.onNodeWithTag("order_detail_hero_share_button").performClick()
        composeTestRule.onNodeWithTag("open_refund_dialog_button").performClick()

        assertEquals(1, backClicked)
        assertEquals(2, invoiceClicked)
        assertEquals(2, shareClicked)
        assertEquals(1, deleteClicked)
        assertEquals(1, refundClicked)
    }

    @Test
    fun statusChange_requiresConfirmation_cancelDoesNotInvoke() {
        val statusChanges = mutableListOf<String>()
        renderDetail(
            order = sampleOrder(status = "processing"),
            onChangeStatus = { statusChanges += it },
        )

        composeTestRule.onNodeWithTag("order_status_chip_completed").performClick()
        composeTestRule.onNodeWithTag("confirm_status_change_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("انصراف").performClick()

        assertTrue("Canceling dialog must not fire status change", statusChanges.isEmpty())
    }

    @Test
    fun statusChange_confirmInvokesCallbackOnce() {
        val statusChanges = mutableListOf<String>()
        renderDetail(
            order = sampleOrder(status = "processing"),
            onChangeStatus = { statusChanges += it },
        )

        composeTestRule.onNodeWithTag("order_status_chip_completed").performClick()
        composeTestRule.onNodeWithTag("confirm_status_change_button").performClick()

        assertEquals(listOf("completed"), statusChanges)
    }

    @Test
    fun offlineReadOnlyState_disablesWritesAndShowsCacheBanner() {
        var retried = false
        renderDetail(
            isOnline = true,
            canWrite = false,
            isFromCache = true,
            loadError = AppError.Timeout(isRead = true),
            onRetry = { retried = true },
        )

        composeTestRule.onNodeWithTag("order_detail_cache_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("order_detail_cache_retry_button").performClick()
        assertTrue(retried)

        assertEquals(0, composeTestRule.onAllNodesWithTag("order_detail_delete_button").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("open_refund_dialog_button").fetchSemanticsNodes().size)
        composeTestRule.onNodeWithTag("order_status_chip_completed").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("order_detail_list")
            .performScrollToNode(hasTestTag("order_tracking_card"))
        composeTestRule.onNodeWithTag("order_tracking_code_input").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("save_tracking_code_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("open_tracking_sms_button").assertIsEnabled()
        assertEquals(0, composeTestRule.onAllNodesWithTag("add_tracking_customer_note_button").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("send_order_note_button").fetchSemanticsNodes().size)
    }

    @Test
    fun customerContactActions_invokeCallbacks() {
        var dialed = ""
        var smsOrderId = -1L
        var emailOrderId = -1L

        renderDetail(
            onDialPhone = { dialed = it },
            onQuickSmsCustomer = { smsOrderId = it.id },
            onEmailCustomer = { emailOrderId = it.id },
        )

        composeTestRule.onNodeWithTag("order_detail_list")
            .performScrollToNode(hasTestTag("order_contact_call_button"))
        composeTestRule.onNodeWithTag("order_contact_call_button").performClick()
        composeTestRule.onNodeWithTag("order_contact_sms_button").performClick()
        composeTestRule.onNodeWithTag("order_contact_email_button").performClick()

        assertEquals("09123456789", dialed)
        assertEquals(201L, smsOrderId)
        assertEquals(201L, emailOrderId)
    }

    @Test
    fun lineItemsAndFinancialSummary_renderUnifiedLedgerWithExpandableRefunds() {
        renderDetail(language = AppLanguage.EN)

        composeTestRule.onNodeWithTag("order_detail_ledger_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("SKU: SHOE-42-BRN", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Var #105")
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithText("Subtotal").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Grand Total").performScrollTo().assertIsDisplayed()

        // Expand refund records
        composeTestRule.onNodeWithTag("order_refunds_toggle").performScrollTo().performClick()
        composeTestRule.onNodeWithText("کسر موجودی یک سایز").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun trackingSection_copySaveNoteAndSmsCallbacksWork() {
        var copied = ""
        var saved = 0
        var addedNote = 0
        var openedSms = 0

        renderDetail(
            onCopyTracking = { copied = it },
            onSaveTracking = { saved++ },
            onAddTrackingAsCustomerNote = { addedNote++ },
            onOpenTrackingSmsDialog = { openedSms++ },
        )

        composeTestRule.onNodeWithTag("order_detail_list")
            .performScrollToNode(hasTestTag("order_tracking_card"))
        composeTestRule.mainClock.advanceTimeBy(300L)

        composeTestRule.onNodeWithTag("tracking_saved_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("copy_tracking_code_button").performClick()
        composeTestRule.onNodeWithTag("save_tracking_code_button").performClick()
        composeTestRule.onNodeWithTag("open_tracking_sms_button").performClick()
        composeTestRule.onNodeWithTag("add_tracking_customer_note_button").performClick()

        assertEquals("123456789012345678901234", copied)
        assertEquals(1, saved)
        assertEquals(1, openedSms)
        assertEquals(1, addedNote)
    }

    @Test
    fun notesSection_distinguishesBuyerPublicPrivateAndGatesSendButton() {
        val sentNotes = mutableListOf<Pair<String, Boolean>>()
        composeTestRule.setContent {
            WooManagerTheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalAppStrings provides AppStrings.forLanguage(AppLanguage.FA),
                    LocalCalendarType provides CalendarType.JALALI,
                    LocalDensity provides Density(density = 1f, fontScale = 1f),
                ) {
                    var noteText by remember { mutableStateOf("") }
                    var isCustomer by remember { mutableStateOf(false) }
                    Box(modifier = Modifier.width(393.dp).height(900.dp)) {
                        OrderDetailContent(
                            order = sampleOrder(),
                            notes = sampleNotes,
                            isLoading = false,
                            isFromCache = false,
                            loadError = null,
                            isOnline = true,
                            canWrite = true,
                            orderStatuses = defaultStatuses,
                            statusLabels = defaultStatuses.associate { it.slug to it.label },
                            currencyFallback = "IRR",
                            convertIrrToToman = true,
                            language = AppLanguage.FA,
                            calendarType = CalendarType.JALALI,
                            zoneId = ZoneId.of("Asia/Tehran"),
                            trackingInput = "",
                            isSavingTracking = false,
                            noteText = noteText,
                            isCustomerNote = isCustomer,
                            onBack = {},
                            onRetry = {},
                            onShare = {},
                            onOpenInvoice = {},
                            onOpenRefund = {},
                            onRequestDelete = {},
                            onChangeStatus = {},
                            onDialPhone = {},
                            onQuickSmsCustomer = {},
                            onEmailCustomer = {},
                            onTrackingInputChange = {},
                            onSaveTracking = {},
                            onAddTrackingAsCustomerNote = {},
                            onOpenTrackingSmsDialog = {},
                            onCopyTracking = {},
                            onNoteTextChange = { noteText = it },
                            onCustomerNoteChange = { isCustomer = it },
                            onSendNote = {
                                sentNotes += noteText to isCustomer
                                noteText = ""
                            },
                        )
                    }
                }
            }
        }

        composeTestRule.onNodeWithTag("order_detail_list")
            .performScrollToNode(hasTestTag("send_order_note_button"))

        composeTestRule.onNodeWithTag("order_buyer_note").assertIsDisplayed()
        composeTestRule.onNodeWithTag("order_note_public_501").assertIsDisplayed()
        composeTestRule.onNodeWithTag("order_note_private_502").assertIsDisplayed()
        composeTestRule.onNodeWithTag("send_order_note_button").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("note_audience_customer").performClick()
        composeTestRule.onNodeWithTag("order_note_input").performTextInput("بسته ارسال شد")
        composeTestRule.onNodeWithTag("send_order_note_button").assertIsEnabled().performClick()

        assertEquals(listOf("بسته ارسال شد" to true), sentNotes)
    }

    @Test
    fun emptyNotesAndMissingContactInfo_showGracefulFallbacks() {
        renderDetail(
            order = sampleOrder(
                phone = "",
                email = "",
                billingAddress = "",
                shippingAddress = "",
                customerNote = "",
            ).copy(
                billing = Address(firstName = "", lastName = ""),
                shipping = Address(firstName = "", lastName = ""),
            ),
            notes = emptyList(),
            language = AppLanguage.EN,
        )

        composeTestRule.onNodeWithTag("order_detail_list")
            .performScrollToNode(hasTestTag("order_notes_empty"))
        composeTestRule.onNodeWithTag("order_notes_empty").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodesWithTag("order_contact_call_button").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("order_contact_email_button").fetchSemanticsNodes().size)
    }

    @Test
    fun narrow320dpLargeFontPersianLight_rendersWithoutOverflowCrash() {
        renderDetail(
            order = sampleOrder(
                total = "98765432100000",
                lineItems = listOf(
                    OrderLineItem(
                        id = 1L,
                        name = "نام بسیار طولانی محصول برای بررسی چیدمان و جلوگیری از برش در نمایشگرهای کوچک با فونت درشت",
                        productId = 10L,
                        variationId = 20L,
                        quantity = 12,
                        subtotal = BigDecimal("98765432100000"),
                        total = BigDecimal("98765432100000"),
                        sku = "ULTRA-LONG-SKU-CODE-2026-XYZ",
                        price = BigDecimal("8230452675000"),
                    ),
                ),
            ),
            language = AppLanguage.FA,
            darkTheme = false,
            width = 320.dp,
            height = 760.dp,
            fontScale = 1.5f,
        )
        composeTestRule.onNodeWithTag("order_detail_hero_card").assertIsDisplayed()
    }

    @Test
    fun phone360dpPersianDark_rendersCleanly() {
        renderDetail(
            language = AppLanguage.FA,
            darkTheme = true,
            width = 360.dp,
            height = 800.dp,
        )
        composeTestRule.onNodeWithTag("order_detail_hero_card").assertIsDisplayed()
    }

    @Test
    fun phone393dpLargeFontEnglishLight_rendersCleanly() {
        renderDetail(
            language = AppLanguage.EN,
            darkTheme = false,
            width = 393.dp,
            height = 852.dp,
            fontScale = 1.3f,
        )
        composeTestRule.onNodeWithTag("order_detail_hero_card").assertIsDisplayed()
    }

    @Test
    fun medium640dpPersianLight_rendersCleanly() {
        renderDetail(
            language = AppLanguage.FA,
            darkTheme = false,
            width = 640.dp,
            height = 900.dp,
        )
        composeTestRule.onNodeWithTag("order_detail_hero_card").assertIsDisplayed()
    }

    @Test
    fun tablet840dpEnglishDark_rendersTwoColumnLayout() {
        renderDetail(
            language = AppLanguage.EN,
            darkTheme = true,
            width = 840.dp,
            height = 1024.dp,
        )
        // Left column hero and right column unified ledger render side-by-side above the fold
        composeTestRule.onNodeWithTag("order_detail_hero_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("order_detail_ledger_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("order_detail_customer_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("order_billing_address").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("order_shipping_address").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("order_tracking_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun loadingAndErrorStates_renderCleanly() {
        renderDetail(
            order = null,
            isLoading = true,
        )
        composeTestRule.onNodeWithTag("order_detail_back_button").assertIsDisplayed()
    }

    @Test
    fun errorState_showsRetryAndInvokesCallback() {
        var retried = false
        renderDetail(
            order = null,
            isLoading = false,
            loadError = AppError.Http(code = 404, serverMessage = "Not found"),
            onRetry = { retried = true },
        )
        composeTestRule.onNodeWithText(AppStrings.forLanguage(AppLanguage.FA).retry).performClick()
        assertTrue(retried)
    }

    @Test
    fun trackingSmsDialog_updatesPreviewWhenTemplateEdited() {
        val order = sampleOrder()
        var launchedBody = ""
        composeTestRule.setContent {
            WooManagerTheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalAppStrings provides AppStrings.forLanguage(AppLanguage.FA),
                    LocalCalendarType provides CalendarType.JALALI,
                    LocalDensity provides Density(density = 1f, fontScale = 1f),
                ) {
                    TrackingSmsDialog(
                        order = order,
                        storeName = "فروشگاه نمونه",
                        trackingCode = "9876543210",
                        initialTemplate = OrderTrackingHelper.DEFAULT_SMS_TEMPLATE_FA,
                        isFa = true,
                        onDismiss = {},
                        onLaunchSms = { _, body, _ -> launchedBody = body },
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("tracking_sms_preview_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tracking_sms_template_input").performTextInput(" #")
        composeTestRule.onNodeWithTag("launch_tracking_sms_button").assertIsEnabled().performClick()

        assertTrue(launchedBody.contains("9876543210"))
    }

    @Test
    fun confirmTrackingNoteDialog_invokesConfirmAndSmsCallbacks() {
        var confirmed = false
        var smsOpened = false
        composeTestRule.setContent {
            WooManagerTheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalAppStrings provides AppStrings.forLanguage(AppLanguage.FA),
                    LocalCalendarType provides CalendarType.JALALI,
                    LocalDensity provides Density(density = 1f, fontScale = 1f),
                ) {
                    ConfirmTrackingNoteDialog(
                        notePreview = "کد رهگیری مرسوله شما: 9876543210",
                        isFa = true,
                        hasPhone = true,
                        onDismiss = {},
                        onConfirm = { confirmed = true },
                        onSendSmsAfter = { smsOpened = true },
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("tracking_note_open_sms_button").performClick()
        composeTestRule.onNodeWithTag("confirm_tracking_note_button").performClick()
        assertTrue(smsOpened)
        assertTrue(confirmed)
    }
}
