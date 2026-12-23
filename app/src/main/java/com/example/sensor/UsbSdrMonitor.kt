package com.example.sensor

import android.content.Context
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import com.example.data.model.UsbSdrDeviceInfo

class UsbSdrMonitor(private val context: Context) {

    private val knownSdrIds: Map<Pair<Int, Int>, String> = mapOf(
        (0x0BDA to 0x2838) to "RTL-SDR (RTL2832U / R820T)",
        (0x0BDA to 0x2832) to "RTL-SDR (RTL2832U)",
        (0x1D50 to 0x6089) to "HackRF One",
        (0x1D50 to 0x60A1) to "Airspy R2 / Mini",
        (0x1D50 to 0x6018) to "Ubertooth One",
        (0x03EB to 0x800C) to "Airspy HF+",
        (0x1DF7 to 0x2500) to "SDRplay RSP1",
        (0x1DF7 to 0x3000) to "SDRplay RSP1A",
        (0x1DF7 to 0x3010) to "SDRplay RSP2",
        (0x04D8 to 0xFB31) to "FUNcube Dongle Pro+"
    )

    fun scanConnectedUsbDevices(): List<UsbSdrDeviceInfo> {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return emptyList()
        return try {
            usbManager.deviceList.values.map { device: UsbDevice ->
                val pair = device.vendorId to device.productId
                val sdrLabel = knownSdrIds[pair]
                UsbSdrDeviceInfo(
                    deviceName = device.deviceName.orEmpty(),
                    manufacturerName = device.manufacturerName.orEmpty().ifBlank { "Inconnu" },
                    productName = device.productName.orEmpty().ifBlank { "Périphérique USB" },
                    vendorId = device.vendorId,
                    productId = device.productId,
                    isKnownSdr = sdrLabel != null,
                    sdrTypeLabel = sdrLabel ?: "Périphérique USB générique"
                )
            }.sortedByDescending { it.isKnownSdr }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
