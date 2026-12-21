package com.maktubcompany.easy_blue_printer.plugin.di

import com.maktubcompany.easy_blue_printer.plugin.data.datasource.BluetoothDataSource
import com.maktubcompany.easy_blue_printer.plugin.data.repository.BluetoothRepositoryImpl
import com.maktubcompany.easy_blue_printer.plugin.domain.repository.BluetoothRepository
import com.maktubcompany.easy_blue_printer.plugin.domain.usecase.ConfigurePrinterUseCase
import com.maktubcompany.easy_blue_printer.plugin.domain.usecase.ConnectDeviceUseCase
import com.maktubcompany.easy_blue_printer.plugin.domain.usecase.DeviceIsConneceted
import com.maktubcompany.easy_blue_printer.plugin.domain.usecase.DisconnectDeviceUseCase
import com.maktubcompany.easy_blue_printer.plugin.domain.usecase.FeedLineUseCase
import com.maktubcompany.easy_blue_printer.plugin.domain.usecase.HandleLinkLostUseCase
import com.maktubcompany.easy_blue_printer.plugin.domain.usecase.PrintUseCase
import com.maktubcompany.easy_blue_printer.plugin.domain.usecase.GetPairedDevices
import com.maktubcompany.easy_blue_printer.plugin.domain.usecase.PrintImageUseCase
import com.maktubcompany.easy_blue_printer.plugin.domain.usecase.CommitPrintUseCase

object AppModule {
    private val bluetoothDataSource = BluetoothDataSource()
    private val bluetoothRepository: BluetoothRepository = BluetoothRepositoryImpl(bluetoothDataSource)

    val getPairedDevices = GetPairedDevices(bluetoothRepository)
    val connectDeviceUseCase = ConnectDeviceUseCase(bluetoothRepository)
    val printUseCase = PrintUseCase(bluetoothRepository)
    val disconnectDeviceUseCase = DisconnectDeviceUseCase(bluetoothRepository)
    val handleLinkLostUseCase = HandleLinkLostUseCase(bluetoothRepository)
    val feedLineUseCase = FeedLineUseCase(bluetoothRepository)
    val isConnectedUseCase = DeviceIsConneceted(bluetoothRepository)
    val printImageUseCase = PrintImageUseCase(bluetoothRepository)
    val configurePrinterUseCase = ConfigurePrinterUseCase(bluetoothRepository)
    val commitPrintUseCase = CommitPrintUseCase(bluetoothRepository)
}