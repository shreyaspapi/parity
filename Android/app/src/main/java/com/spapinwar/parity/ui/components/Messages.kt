package com.spapinwar.parity.ui.components

import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.spapinwar.parity.R
import com.spapinwar.parity.data.FlexibleString
import com.spapinwar.parity.data.ParityError
import com.spapinwar.parity.ui.UnraidFormat
import java.util.Locale

/** Localized text for an error; GraphQL messages from the server are shown as sent. */
@Composable
fun errorText(error: Throwable): String = when (error) {
    is ParityError.MissingCredentials -> stringResource(R.string.android_missingCredentials)
    is ParityError.InvalidUrl -> stringResource(R.string.android_invalidUrl)
    is ParityError.NoServerAddress -> stringResource(R.string.login_errorNoServerIP)
    is ParityError.NoApiKey -> stringResource(R.string.login_errorNoApiKey)
    is ParityError.HttpStatus -> when {
        error.code == 401 || error.code == 403 -> stringResource(R.string.errors_unauthorized)
        error.code == 404 -> stringResource(R.string.errors_notFound)
        error.code >= 500 -> stringResource(R.string.errors_serverError)
        else -> stringResource(R.string.android_httpStatus, error.code)
    }
    is ParityError.EmptyData -> stringResource(R.string.android_emptyResponse)
    is ParityError.Unreadable -> stringResource(R.string.android_unreadableResponse)
    is ParityError.Timeout -> stringResource(R.string.errors_timeout)
    is ParityError.UntrustedCertificate -> stringResource(R.string.android_untrustedCertificate)
    is ParityError.Network -> {
        val detail = error.cause?.message
        val base = stringResource(R.string.errors_network)
        if (detail.isNullOrBlank()) base else "$base\n$detail"
    }
    is ParityError.Server -> error.message ?: stringResource(R.string.errors_generic)
    else -> error.localizedMessage ?: stringResource(R.string.errors_generic)
}

/** "23d 4h" / "5h 12m" in the current locale's narrow unit style. */
fun formatUptime(value: FlexibleString?): String? {
    val seconds = UnraidFormat.uptimeSeconds(value) ?: return null
    val (first, second) = UnraidFormat.uptimeParts(seconds)
    fun measure(part: Pair<Long, UnraidFormat.UptimeUnit>) = Measure(
        part.first,
        when (part.second) {
            UnraidFormat.UptimeUnit.DAY -> MeasureUnit.DAY
            UnraidFormat.UptimeUnit.HOUR -> MeasureUnit.HOUR
            UnraidFormat.UptimeUnit.MINUTE -> MeasureUnit.MINUTE
        },
    )
    val measures = listOfNotNull(measure(first), measure(second).takeIf { second.first > 0 })
    return MeasureFormat.getInstance(Locale.getDefault(), MeasureFormat.FormatWidth.NARROW)
        .formatMeasures(*measures.toTypedArray())
}
