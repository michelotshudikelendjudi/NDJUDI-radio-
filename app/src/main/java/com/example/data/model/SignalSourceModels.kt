package com.example.data.model

enum class SignalCategoryBadge(val label: String, val simRequirement: String) {
    WIFI_IP("Wi-Fi / IP", "Sans SIM"),
    BLE_SHORT("Bluetooth LE", "Sans SIM"),
    CELL_SIM("Cellulaire", "Avec SIM"),
    RADIO_PMR_SDR("Radio VHF/UHF", "Sans SIM · SDR requis"),
    RADIO_IP_DISTANT("Radio IP 500 km", "Réseau IP")
}

data class UsbSdrDeviceInfo(
    val deviceName: String,
    val manufacturerName: String,
    val productName: String,
    val vendorId: Int,
    val productId: Int,
    val isKnownSdr: Boolean,
    val sdrTypeLabel: String
) {
    val vidPidHex: String
        get() = "%04X:%04X".format(vendorId, productId)
}

data class RadioBandReference(
    val id: String,
    val name: String,
    val frequencyRange: String,
    val simBased: Boolean,
    val usageSummary: String,
    val phoneHardwareSupport: String,
    val requiresExternalSdr: Boolean
)

val ReferenceRadioBands = listOf(
    RadioBandReference(
        id = "pmr446",
        name = "PMR446 (Talkies-walkies libres)",
        frequencyRange = "446,0 – 446,2 MHz (UHF)",
        simBased = false,
        usageSummary = "Communications radio directes sans carte SIM ni réseau (analogique FM / dPMR).",
        phoneHardwareSupport = "Non capté par l'antenne interne du téléphone.",
        requiresExternalSdr = true
    ),
    RadioBandReference(
        id = "vhf_pro",
        name = "VHF professionnelle & sécurité",
        frequencyRange = "136 – 174 MHz (VHF)",
        simBased = false,
        usageSummary = "Radios portatives/mobiles sans SIM (sécurité privée, secours, services publics). Souvent numériques/chiffrées.",
        phoneHardwareSupport = "Non capté sans récepteur SDR externe (bande hors Wi-Fi/cellulaire).",
        requiresExternalSdr = true
    ),
    RadioBandReference(
        id = "uhf_pro",
        name = "UHF professionnelle (DMR / TETRA / P25)",
        frequencyRange = "380 – 470 MHz (UHF)",
        simBased = false,
        usageSummary = "Réseaux radio de terrain et talkies-walkies pro. Les flux chiffrés (police/armée) ne sont pas décodables.",
        phoneHardwareSupport = "Non capté par le téléphone seul. Le chiffrement empêche toute écoute.",
        requiresExternalSdr = true
    ),
    RadioBandReference(
        id = "airband",
        name = "Aviation civile (VHF AM)",
        frequencyRange = "118 – 137 MHz",
        simBased = false,
        usageSummary = "Communications vocales aéronautiques AM en clair selon la réglementation locale.",
        phoneHardwareSupport = "Récepteur SDR externe requis.",
        requiresExternalSdr = true
    ),
    RadioBandReference(
        id = "marine",
        name = "Marine VHF",
        frequencyRange = "156 – 162 MHz",
        simBased = false,
        usageSummary = "Canaux maritimes de détresse et navigation.",
        phoneHardwareSupport = "Récepteur SDR externe requis.",
        requiresExternalSdr = true
    ),
    RadioBandReference(
        id = "wifi",
        name = "Wi-Fi (2,4 / 5 / 6 GHz)",
        frequencyRange = "2400 – 7125 MHz",
        simBased = false,
        usageSummary = "Réseaux locaux sans fil (routeurs, points d'accès).",
        phoneHardwareSupport = "Capté directement par ce téléphone.",
        requiresExternalSdr = false
    ),
    RadioBandReference(
        id = "ble",
        name = "Bluetooth LE",
        frequencyRange = "2402 – 2480 MHz",
        simBased = false,
        usageSummary = "Balises, accessoires et capteurs courte portée sans SIM.",
        phoneHardwareSupport = "Capté directement par ce téléphone.",
        requiresExternalSdr = false
    ),
    RadioBandReference(
        id = "cell",
        name = "Réseaux cellulaires (2G/3G/4G/5G)",
        frequencyRange = "700 – 3700 MHz",
        simBased = true,
        usageSummary = "Téléphonie mobile et données liées à une carte SIM et un opérateur.",
        phoneHardwareSupport = "Capté directement par le modem du téléphone.",
        requiresExternalSdr = false
    )
)
