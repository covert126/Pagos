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

    // Only expenses are tracked (incomes are out of scope for now), so anything that is not money
    // actually spent is discarded. All entries are normalized: lowercase, no accents.
    val DISCARD =
        listOf(
            // Failed purchases, security and marketing
            "rechazad", "declinad", "codigo", "clave", "otp", "promocion", "oferta", "descuento",
            "inicio de sesion",
            // Money coming in
            "recibiste", "te enviaron", "abono", "deposito", "ingreso a",
            // Credit card payments: its purchases were already captured one by one (avoid double counting)
            "pago a tu tarjeta", "pago a la tarjeta", "pago a tarjeta", "pago de tu tarjeta", "pago de la tarjeta",
            "pago de tarjeta", "pago tarjeta de credito", "pago a tu tc", "pago a tc", "pago de tc", "pagaste tu tarjeta",
            // Transfers between the user's own accounts (money moved, not spent)
            "entre tus cuentas", "entre cuentas propias",
            // Refunds and reversals (money coming back, even if the text says "compra")
            "reverso", "reembolso", "devolucion",
            // Reminders and statements (mention "pago" and an amount, but nothing was spent)
            "pago minimo", "fecha limite", "extracto", "recuerda pagar", "proximo pago"
        )

    fun hasPurchase(normalized: String) = PURCHASE.any { normalized.contains(it) }

    fun hasDiscard(normalized: String) = DISCARD.any { normalized.contains(it) }
}
