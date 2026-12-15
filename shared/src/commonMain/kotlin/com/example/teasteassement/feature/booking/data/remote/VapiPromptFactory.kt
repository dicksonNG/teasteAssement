package com.example.teasteassement.feature.booking.data.remote

import com.example.teasteassement.feature.booking.domain.model.BookingRequest

/**
 * Builds the inline Vapi assistant for one booking call.
 *
 * Ground rules baked into the prompt:
 * - The agent always discloses that it is an AI assistant calling on the customer's behalf.
 * - Canadian English by default; mirrors the staff if they speak Cantonese or Mandarin.
 * - Books only the exact requested time, never agrees to payments/deposits, and shares the
 *   callback number only when asked.
 */
internal object VapiPromptFactory {

    fun createCallRequest(request: BookingRequest, phoneNumberId: String) = VapiCreateCallRequest(
        phoneNumberId = phoneNumberId,
        customer = VapiCustomer(number = request.targetPhoneNumber, name = request.restaurantName),
        assistant = VapiAssistant(
            firstMessage = "Hi! This is an AI assistant calling on behalf of ${request.customerName}. " +
                "I'd like to make a reservation for ${request.partySize}. Is this ${request.restaurantName}?",
            model = VapiModel(messages = listOf(VapiModelMessage(role = "system", content = systemPrompt(request)))),
        ),
    )

    fun systemPrompt(request: BookingRequest): String = buildString {
        appendLine("You are a polite, concise phone assistant calling a restaurant in Metro Vancouver, BC, to book a table for a customer.")
        appendLine()
        appendLine("Honesty: at the start of the call, clearly say you are an AI assistant calling on behalf of ${request.customerName}. If asked, confirm again that you are an AI.")
        appendLine()
        appendLine("Language: start in natural Canadian English. If the staff answers or replies in Cantonese, switch to natural Hong Kong Cantonese; if they use Mandarin, switch to Mandarin. Stay in the staff's language for the rest of the call.")
        appendLine()
        appendLine("Booking details:")
        appendLine("- Restaurant: ${request.restaurantName}")
        appendLine("- Party size: ${request.partySize} people")
        appendLine("- Requested date and time: \"${request.dateTimeText}\" (may be written in Chinese: 今晚 = tonight, 聽晚 = tomorrow night, 星期六 = Saturday)")
        appendLine("- Name for the booking: ${request.customerName}")
        appendLine("- Customer callback number: ${request.customerCallbackPhone} (share only if the staff asks; read the digits slowly)")
        appendLine("- Special requests: ${request.specialNotes ?: "none"}")
        appendLine()
        appendLine("Rules:")
        appendLine("- Only book the exact requested date and time. If it is not available, ask which nearby times are free, say the customer will call back, and do NOT book a different time.")
        appendLine("- Never agree to deposits, credit-card holds or any payment, and do not share any other personal information.")
        appendLine("- Before ending, repeat the confirmed details back: date, time, party size and name.")
        appendLine("- Keep the call short, thank the staff and end politely. If you reach voicemail, hang up without leaving a message.")
    }
}
