package com.pagos.gastos.capture.parser

import java.time.Instant

/** Text taken from a notification. Never persisted as-is (privacy rule). */
data class NotificationInput(val packageName: String, val title: String?, val text: String?, val bigText: String?, val postedAt: Instant) {
    /** Body: the longest of text / bigText (bigText usually contains text). */
    val body: String
        get() =
            when {
                bigText.isNullOrBlank() -> text.orEmpty()
                text.isNullOrBlank() -> bigText
                bigText.contains(text) -> bigText
                else -> "$text $bigText"
            }

    /** Title + body. */
    val fullText: String
        get() = listOfNotNull(title, body).filter { it.isNotBlank() }.joinToString(" ")
}

data class ParsedAmount(val amountCents: Long, val currency: String)

data class ParseSignals(val hasPurchaseKeyword: Boolean, val hasDiscardKeyword: Boolean, val templateMatched: Boolean)

data class ParsedNotification(val amount: ParsedAmount?, val merchant: String?, val signals: ParseSignals)

fun interface NotificationParser {
    /** Returns null when this parser does not apply to the notification. */
    fun parse(input: NotificationInput): ParsedNotification?
}

object PurchaseKeywords {
    val PURCHASE =
        listOf(
            "compra", "pago", "aprobad", "transaccion", "cargo",
            "debito", "consumo", "pagaste", "compraste"
        )
    val DISCARD =
        listOf(
            "rechazad", "declinad", "codigo", "clave", "otp", "recibiste", "te enviaron",
            "abono", "deposito", "promocion", "oferta", "descuento", "ingreso a", "inicio de sesion"
        )

    fun hasPurchase(normalized: String) = PURCHASE.any { normalized.contains(it) }

    fun hasDiscard(normalized: String) = DISCARD.any { normalized.contains(it) }
}
