package com.spapinwar.parity.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.nullable
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import java.util.Locale
import java.util.UUID

enum class SessionState { LOADING, SIGNED_OUT, SIGNED_IN }

data class UnraidCredentials(
    val serverUrl: String,
    val apiKey: String,
    val allowsSelfSignedCertificate: Boolean = false,
)

@Serializable
data class SavedServer(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val serverURL: String,
    val allowsSelfSignedCertificate: Boolean = false,
)

enum class AppTheme { SYSTEM, LIGHT, DARK }

enum class NotificationListType(val raw: String) { UNREAD("UNREAD"), ARCHIVE("ARCHIVE") }

enum class NotificationImportanceFilter(val raw: String) {
    ALL("ALL"), ALERT("ALERT"), WARNING("WARNING"), INFO("INFO")
}

data class AppSettings(
    /** Seconds between automatic refreshes; 0 disables polling. */
    val pollingSeconds: Int = 5,
    val theme: AppTheme = AppTheme.SYSTEM,
    /** One of [AppLocale.tag], or null to follow the device language. */
    val localeTag: String? = null,
)

/** Languages shipped in the string resources, in the same order as the iOS picker. */
enum class AppLocale(val tag: String, val displayName: String) {
    EN("en", "English"),
    ES("es", "Español"),
    FR("fr", "Français"),
    DE("de", "Deutsch"),
    PT("pt", "Português"),
    ZH_HANS("zh-Hans", "简体中文"),
    JA("ja", "日本語"),
    IT("it", "Italiano"),
    KO("ko", "한국어"),
    RU("ru", "Русский"),
    NL("nl", "Nederlands"),
    PL("pl", "Polski"),
    TR("tr", "Türkçe"),
    AR("ar", "العربية"),
    SV("sv", "Svenska");

    /** Locale used for resources; zh-Hans maps to the values-zh-rCN folder. */
    val locale: Locale
        get() = if (this == ZH_HANS) Locale.SIMPLIFIED_CHINESE else Locale.forLanguageTag(tag)

    companion object {
        fun fromTag(tag: String?): AppLocale? = entries.firstOrNull { it.tag == tag }

        /** Best match for the device's language list, falling back to English. */
        fun bestMatch(languageTags: List<String>): AppLocale {
            for (tag in languageTags) {
                fromTag(tag)?.let { return it }
                val language = Locale.forLanguageTag(tag).language
                if (language == "zh") return ZH_HANS
                fromTag(language)?.let { return it }
            }
            return EN
        }
    }
}

// region GraphQL payloads

@Serializable
data class GraphQLServerError(val message: String = "")

@Serializable
data class DashboardData(
    val info: SystemInfo? = null,
    val metrics: Metrics? = null,
    val array: ArrayInfo? = null,
    val docker: DockerInfo? = null,
    val shares: List<Share>? = null,
    val vars: Vars? = null,
    val registration: Registration? = null,
)

@Serializable
data class SystemInfo(
    val time: String? = null,
    val os: OSInfo? = null,
    val cpu: CPUInfo? = null,
    val baseboard: Baseboard? = null,
    val devices: Devices? = null,
    val versions: Versions? = null,
)

@Serializable
data class OSInfo(
    val platform: String? = null,
    val distro: String? = null,
    val release: String? = null,
    val uptime: FlexibleString? = null,
    val hostname: String? = null,
    val kernel: String? = null,
)

@Serializable
data class CPUInfo(
    val manufacturer: String? = null,
    val brand: String? = null,
    @Serializable(with = LenientIntSerializer::class) val cores: Int? = null,
    @Serializable(with = LenientIntSerializer::class) val threads: Int? = null,
    @Serializable(with = LenientDoubleSerializer::class) val speed: Double? = null,
    /** A string on older APIs, a list of strings on newer ones. Not displayed. */
    val flags: JsonElement? = null,
)

@Serializable
data class Baseboard(
    val manufacturer: String? = null,
    val model: String? = null,
    val version: String? = null,
    @Serializable(with = LenientDoubleSerializer::class) val memMax: Double? = null,
    @Serializable(with = LenientDoubleSerializer::class) val memSlots: Double? = null,
)

@Serializable
data class Devices(val network: List<NetworkInterface>? = null)

@Serializable
data class NetworkInterface(
    val iface: String = "",
    val model: String? = null,
    val vendor: String? = null,
    val mac: String? = null,
    val virtual: Boolean? = null,
    @Serializable(with = LenientStringSerializer::class) val speed: String? = null,
    val dhcp: Boolean? = null,
)

@Serializable
data class Versions(val core: CoreVersions? = null)

@Serializable
data class CoreVersions(
    val unraid: String? = null,
    val api: String? = null,
    val kernel: String? = null,
)

@Serializable
data class Metrics(
    val cpu: CPUMetrics? = null,
    val memory: MemoryMetrics? = null,
)

@Serializable
data class CPUMetrics(
    @Serializable(with = LenientDoubleSerializer::class) val percentTotal: Double? = null,
    val cpus: List<CPUCore>? = null,
)

@Serializable
data class CPUCore(
    @Serializable(with = LenientDoubleSerializer::class) val percentTotal: Double? = null,
    @Serializable(with = LenientDoubleSerializer::class) val percentUser: Double? = null,
    @Serializable(with = LenientDoubleSerializer::class) val percentSystem: Double? = null,
    @Serializable(with = LenientDoubleSerializer::class) val percentIdle: Double? = null,
)

@Serializable
data class MemoryMetrics(
    val total: FlexibleString? = null,
    val used: FlexibleString? = null,
    val free: FlexibleString? = null,
    val available: FlexibleString? = null,
    @Serializable(with = LenientDoubleSerializer::class) val percentTotal: Double? = null,
)

@Serializable
data class ArrayInfo(
    val state: String? = null,
    val capacity: ArrayCapacity? = null,
    val disks: List<Disk>? = null,
    val caches: List<Disk>? = null,
    val boot: Disk? = null,
)

@Serializable
data class ArrayCapacity(
    val kilobytes: DiskCapacity? = null,
    val disks: DiskCapacity? = null,
)

/** The API returns these as strings ("123456"); older builds used numbers. */
@Serializable
data class DiskCapacity(
    @Serializable(with = LenientDoubleSerializer::class) val total: Double? = null,
    @Serializable(with = LenientDoubleSerializer::class) val used: Double? = null,
    @Serializable(with = LenientDoubleSerializer::class) val free: Double? = null,
)

@Serializable
data class Disk(
    val name: String = "",
    val size: FlexibleString? = null,
    val status: String? = null,
    @Serializable(with = LenientDoubleSerializer::class) val temp: Double? = null,
    val device: String? = null,
    val fsType: String? = null,
    val type: String? = null,
    @Serializable(with = LenientDoubleSerializer::class) val fsSize: Double? = null,
    @Serializable(with = LenientDoubleSerializer::class) val fsFree: Double? = null,
    @Serializable(with = LenientDoubleSerializer::class) val fsUsed: Double? = null,
)

@Serializable
data class DockerInfo(val containers: List<DockerContainer>? = null)

@Serializable
data class DockerContainer(
    val id: String,
    val names: List<String> = emptyList(),
    val image: String? = null,
    val state: String? = null,
    val status: String? = null,
    val autoStart: Boolean? = null,
    val ports: List<DockerPort>? = null,
    val created: FlexibleString? = null,
) {
    val displayName: String get() = names.firstOrNull()?.trim('/')?.takeIf { it.isNotEmpty() } ?: id
    val isRunning: Boolean get() = state.equals("running", ignoreCase = true)
}

@Serializable
data class DockerPort(
    @Serializable(with = LenientIntSerializer::class) val privatePort: Int? = null,
    @Serializable(with = LenientIntSerializer::class) val publicPort: Int? = null,
    val type: String? = null,
)

@Serializable
data class VirtualMachine(
    val id: String,
    val name: String? = null,
    val state: String? = null,
) {
    val displayName: String get() = name?.takeIf { it.isNotBlank() } ?: id
    val isRunning: Boolean get() = state.equals("running", ignoreCase = true)
}

@Serializable
data class NotificationPayload(
    val overview: NotificationOverview? = null,
    val list: List<UnraidNotification> = emptyList(),
)

@Serializable
data class NotificationOverview(
    val unread: NotificationCounts? = null,
    val archive: NotificationCounts? = null,
)

@Serializable
data class NotificationCounts(
    val info: Int? = null,
    val warning: Int? = null,
    val alert: Int? = null,
    val total: Int? = null,
)

@Serializable
data class UnraidNotification(
    val id: String,
    val title: String? = null,
    val subject: String? = null,
    val description: String? = null,
    val importance: String? = null,
    val type: String? = null,
    val link: String? = null,
    val timestamp: String? = null,
    val formattedTimestamp: String? = null,
)

@Serializable
data class Share(
    val name: String = "",
    @Serializable(with = LenientDoubleSerializer::class) val size: Double? = null,
    @Serializable(with = LenientDoubleSerializer::class) val used: Double? = null,
    @Serializable(with = LenientDoubleSerializer::class) val free: Double? = null,
    val comment: String? = null,
)

@Serializable
data class Vars(val name: String? = null, val version: String? = null)

@Serializable
data class Registration(val type: String? = null, val state: String? = null)

// endregion

/** A JSON value the API sends either as a string or a number (BigInt fields, uptime). */
@Serializable(with = FlexibleStringSerializer::class)
sealed interface FlexibleString {
    data class Text(val value: String) : FlexibleString
    data class Number(val value: Double) : FlexibleString

    val doubleValue: Double?
        get() = when (this) {
            is Number -> value
            is Text -> value.trim().toDoubleOrNull()
        }

    companion object {
        fun of(value: Double): FlexibleString = Number(value)
        fun of(value: String): FlexibleString = Text(value)
    }
}

object FlexibleStringSerializer : KSerializer<FlexibleString> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("com.spapinwar.parity.FlexibleString", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): FlexibleString {
        val element = (decoder as JsonDecoder).decodeJsonElement()
        val primitive = element as? JsonPrimitive ?: return FlexibleString.Text(element.toString())
        return if (primitive.isString) {
            FlexibleString.Text(primitive.content)
        } else {
            primitive.doubleOrNull?.let { FlexibleString.Number(it) } ?: FlexibleString.Text(primitive.content)
        }
    }

    override fun serialize(encoder: Encoder, value: FlexibleString) {
        val json = encoder as JsonEncoder
        when (value) {
            is FlexibleString.Text -> json.encodeJsonElement(JsonPrimitive(value.value))
            is FlexibleString.Number -> json.encodeJsonElement(JsonPrimitive(value.value))
        }
    }
}

/** Accepts a number or a numeric string; anything else decodes as null instead of failing the response. */
object LenientDoubleSerializer : KSerializer<Double?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("com.spapinwar.parity.LenientDouble", PrimitiveKind.DOUBLE).nullable

    override fun deserialize(decoder: Decoder): Double? {
        val primitive = (decoder as JsonDecoder).decodeJsonElement() as? JsonPrimitive ?: return null
        if (primitive is JsonNull) return null
        return primitive.content.trim().toDoubleOrNull()
    }

    override fun serialize(encoder: Encoder, value: Double?) {
        (encoder as JsonEncoder).encodeJsonElement(if (value == null) JsonNull else JsonPrimitive(value))
    }
}

object LenientIntSerializer : KSerializer<Int?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("com.spapinwar.parity.LenientInt", PrimitiveKind.INT).nullable

    override fun deserialize(decoder: Decoder): Int? =
        LenientDoubleSerializer.deserialize(decoder)?.toInt()

    override fun serialize(encoder: Encoder, value: Int?) {
        (encoder as JsonEncoder).encodeJsonElement(if (value == null) JsonNull else JsonPrimitive(value))
    }
}

/** Accepts any JSON primitive as text (some fields are numbers on one API version, strings on another). */
object LenientStringSerializer : KSerializer<String?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("com.spapinwar.parity.LenientString", PrimitiveKind.STRING).nullable

    override fun deserialize(decoder: Decoder): String? =
        when (val element = (decoder as JsonDecoder).decodeJsonElement()) {
            is JsonNull -> null
            is JsonPrimitive -> element.booleanOrNull?.toString() ?: element.content
            is JsonArray, is JsonObject -> element.toString()
        }

    override fun serialize(encoder: Encoder, value: String?) {
        (encoder as JsonEncoder).encodeJsonElement(if (value == null) JsonNull else JsonPrimitive(value))
    }
}
