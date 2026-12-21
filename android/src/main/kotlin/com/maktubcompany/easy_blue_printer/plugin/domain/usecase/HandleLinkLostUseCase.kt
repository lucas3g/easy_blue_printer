package com.maktubcompany.easy_blue_printer.plugin.domain.usecase

import com.maktubcompany.easy_blue_printer.plugin.domain.repository.BluetoothRepository

class HandleLinkLostUseCase(private val repository: BluetoothRepository) {
    fun execute(address: String?): Boolean = repository.onLinkLost(address)
}
