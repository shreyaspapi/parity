package com.spapinwar.parity.data

/** Errors the UI turns into localized messages (see ui/components/Messages.kt). */
sealed class ParityError(message: String? = null, cause: Throwable? = null) : Exception(message, cause) {
    class MissingCredentials : ParityError("Missing server credentials.")
    class InvalidUrl : ParityError("The server URL is invalid.")
    class NoServerAddress : ParityError("No server address.")
    class NoApiKey : ParityError("No API key.")
    class HttpStatus(val code: Int) : ParityError("Server returned HTTP $code.")
    class EmptyData : ParityError("The server returned an empty GraphQL response.")
    class Unreadable(cause: Throwable?) : ParityError("Unreadable response.", cause)
    class Timeout(cause: Throwable?) : ParityError("Request timed out.", cause)
    class UntrustedCertificate(cause: Throwable?) : ParityError("Untrusted certificate.", cause)
    class Network(cause: Throwable?) : ParityError(cause?.message ?: "Network error.", cause)

    /** A message from the server's GraphQL `errors` array, shown as sent. */
    class Server(message: String) : ParityError(message)
}
