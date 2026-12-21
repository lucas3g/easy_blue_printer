package com.maktubcompany.easy_blue_printer.plugin.data.datasource

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothSocket
import android.graphics.BitmapFactory
import android.util.Log
import com.maktubcompany.easy_blue_printer.plugin.domain.entities.BluetoothDeviceEntity
import com.maktubcompany.easy_blue_printer.plugin.utils.Utils
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.UUID


class BluetoothDataSource {
    private val bluetoothAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()

    // Lidos e trocados por threads diferentes: a da conexão, a da impressão e
    // a principal, que recebe a queda do link.
    @Volatile
    private var _device: BluetoothDeviceEntity? = null

    @Volatile
    private var _socket: BluetoothSocket? = null

    /// O socket da tentativa em curso, à parte para que `disconnectToDevice`
    /// consiga interrompê-la: o `connect()` dele só volta quando fecha.
    @Volatile
    private var connectingSocket: BluetoothSocket? = null

    /// Uma conexão por vez: a tentativa automática e o toque do usuário podem
    /// chegar juntos.
    private val connectLock = Any()

    /// `_device` e `_socket` mudam sempre juntos: uma queda entre um e outro
    /// deixaria um socket morto sem aparelho, e nenhuma queda seguinte seria
    /// reconhecida. Nunca segurar durante IO: a thread principal também o usa.
    private val stateLock = Any()

    var paperWidth: Int = 384

    /// O aquecimento pedido pelo chamador, guardado porque o `ESC @` no fim de
    /// cada imagem o apaga e ele precisa ser reposto. `null` mantém o de
    /// fábrica e não manda comando nenhum.
    private var heatingTime: Int? = null

    // Accumulates ESC/POS bytes from printData/printEmptyLine calls.
    // All buffered data is sent as one continuous stream when commitPrint,
    // printEmptyLine, or printImage is called.
    private val printBuffer = ByteArrayOutputStream()

    /// O ritmo do envio, em linhas de raster por segundo. Vem do Dart já
    /// descontada a densidade; o padrão só vale até o primeiro `configurePrinter`.
    private var linesPerSecond: Long = DEFAULT_LINES_PER_SECOND

    private companion object {
        /// Rajadas menores no socket: com 512 bytes, cada escrita já era quase
        /// uma banda inteira de raster despejada de uma vez no buffer.
        const val CHUNK_SIZE = 256

        /// Quantas linhas de raster a impressora queima por segundo, quando o
        /// Dart não mandou nada — o mesmo `PaperConfig.defaultLinesPerSecond`.
        ///
        /// Não muda com a bobina: o que muda é quantos bytes tem cada linha.
        /// Errar para menos custa uma impressão mais lenta; para mais, o
        /// buffer estoura e o papel sai com lixo. 400 estourava em boleto.
        const val DEFAULT_LINES_PER_SECOND = 250L
    }

    fun configurePrinter(paperWidth: Int, heatingTime: Int?, linesPerSecond: Int?) {
        this.paperWidth = paperWidth
        this.heatingTime = heatingTime
        this.linesPerSecond = linesPerSecond?.toLong()?.coerceAtLeast(1L) ?: DEFAULT_LINES_PER_SECOND
        writeHeating()
    }

    /// `ESC 7 n1 n2 n3`: pontos simultâneos, tempo de aquecimento e intervalo.
    /// Só o tempo muda — é ele que escurece o traço. Vai para o buffer como
    /// qualquer outro comando, então só chega à impressora no próximo envio;
    /// mandar agora exigiria um socket que pode nem existir ainda quando a
    /// bobina é configurada.
    private fun writeHeating() {
        val heatingTime = this.heatingTime ?: return
        printBuffer.write(
            byteArrayOf(0x1B, 0x37, 0x07, (heatingTime and 0xFF).toByte(), 0x02)
        )
    }

    fun getPairedDevices(): List<BluetoothDeviceEntity> {
        return bluetoothAdapter?.bondedDevices
            ?.filter { !it.name.isNullOrBlank() && it.name != "Unknown" }
            ?.map { BluetoothDeviceEntity(it.name, it.address) }
            ?: emptyList()
    }

    fun connectToDevice(address: String): Boolean = synchronized(connectLock) {
        val device = bluetoothAdapter?.bondedDevices?.find { it.address == address }
        val uuid = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

        if (device == null) {
            return false
        }

        bluetoothAdapter?.cancelDiscovery()
        closeConnection()

        // Lido antes de conectar: é uma chamada ao sistema, e uma queda durante
        // ela passaria sem ser notada.
        val entity = BluetoothDeviceEntity(device.name ?: "", device.address)
        val socket = device.createRfcommSocketToServiceRecord(uuid)
        connectingSocket = socket
        try {
            socket.connect()
            synchronized(stateLock) {
                _device = entity
                _socket = socket
            }
        } catch (e: IOException) {
            // Sem fechar, cada tentativa com a impressora desligada deixaria
            // um socket aberto para trás.
            closeQuietly(socket)
            throw e
        } finally {
            connectingSocket = null
        }

        // Um `disconnectToDevice` pode ter fechado o socket nesse meio-tempo.
        val connected = socket.isConnected
        if (!connected) closeConnection()
        connected
    }

    /// O link com [address] caiu — ou o de qualquer aparelho, quando é nulo e
    /// o Bluetooth foi desligado. Devolve se era o da impressora conectada.
    ///
    /// O `isConnected` do socket não serve para isso: ele continua verdadeiro
    /// depois que a impressora some, até alguém fechar o socket.
    fun onLinkLost(address: String?): Boolean {
        val socket = synchronized(stateLock) {
            val device = _device ?: return false
            if (address != null && device.address != address) return false
            detachSocket()
        }
        closeQuietly(socket)
        return true
    }

    private fun closeConnection() {
        closeQuietly(synchronized(stateLock) { detachSocket() })
    }

    /// Só com o `stateLock` na mão.
    private fun detachSocket(): BluetoothSocket? {
        val socket = _socket
        _device = null
        _socket = null
        return socket
    }

    private fun closeQuietly(socket: BluetoothSocket?) {
        try {
            socket?.close()
        } catch (e: IOException) {
            Log.w("EasyBluePrinter", "Failed to close the socket", e)
        }
    }

    // Builds ESC/POS bytes and appends to printBuffer — no network IO.
    // Data is only sent when commitPrint(), printEmptyLine(), or printImage() is called.
    fun printData(data: String, size: Int, align: Int, bold: Boolean): Boolean {
        val alignBytes = when (align) {
            0 -> byteArrayOf(0x1B, 0x61, 0x00)
            1 -> byteArrayOf(0x1B, 0x61, 0x01)
            2 -> byteArrayOf(0x1B, 0x61, 0x02)
            else -> byteArrayOf()
        }
        val boldBytes = if (bold) byteArrayOf(0x1B, 0x47, 0x01) else byteArrayOf(0x1B, 0x47, 0x00)
        val sizeBytes = when (size) {
            0 -> byteArrayOf(0x1B, 0x21, 0x03)
            1 -> byteArrayOf(0x1B, 0x21, 0x08)
            2 -> byteArrayOf(0x1B, 0x21, 0x10)
            3 -> byteArrayOf(0x1B, 0x21, 0x30)
            else -> byteArrayOf()
        }
        printBuffer.write(alignBytes)
        printBuffer.write(boldBytes)
        printBuffer.write(sizeBytes)
        printBuffer.write(data.toByteArray())
        printBuffer.write(byteArrayOf(0x0A))
        return true
    }

    // Appends newlines to buffer. The buffer is flushed by commitPrint()
    // when the Dart queue empties, or by printImage() before image data.
    fun printEmptyLine(callTimes: Int): Boolean {
        val newlines = ByteArray(callTimes) { 0x0A }
        printBuffer.write(newlines)
        return true
    }

    // Sends all buffered bytes to the printer. Called by the Dart queue
    // when all enqueued jobs are done (handles text-only receipts).
    fun commitPrint(): Boolean {
        return flushPrintBuffer()
    }

    // Sends buffered bytes as one continuous stream, paced to the speed the
    // paper actually comes out — same rate used for image data.
    private fun flushPrintBuffer(): Boolean {
        val bytes = printBuffer.toByteArray()
        printBuffer.reset()
        if (bytes.isEmpty()) return true
        return sendChunked(bytes)
    }

    /// Quantos bytes de raster a impressora consome por segundo.
    ///
    /// Sai da bobina configurada, e não de um número fixo: são 8 pontos por
    /// byte, então a linha tem 72 bytes na de 80mm (576 pontos) e 48 na de
    /// 58mm (384). Um número fixo de 80mm alimentava a bobina estreita 1,5x
    /// mais rápido do que o papel saía — o envio terminava antes da impressão.
    private fun bytesPerSecond(): Long = (paperWidth / 8).toLong().coerceAtLeast(1L) * linesPerSecond

    private fun sendChunked(bytes: ByteArray): Boolean {
        val chunkSize = CHUNK_SIZE
        // O ritmo acompanha a velocidade do papel, e não um número fixo por
        // chunk: alimentar mais devagar que a impressão só faz a impressora
        // esperar, e mais rápido enche o buffer dela — que é o que fazia o
        // raster ser abandonado no meio.
        val delayMs = (chunkSize * 1000L / bytesPerSecond()).coerceAtLeast(1L)
        // O mesmo socket até o fim: depois de uma queda e reconexão, seguir no
        // socket novo despejaria o meio de um documento na impressora.
        val socket = _socket ?: throw IOException("Impressora desconectada")
        var offset = 0
        while (offset < bytes.size) {
            if (!socket.isConnected) throw IOException("Socket desconectado durante envio")
            val end = minOf(offset + chunkSize, bytes.size)
            val outputStream = socket.outputStream
            var attempt = 0
            while (true) {
                try {
                    outputStream.write(bytes, offset, end - offset)
                    outputStream.flush()
                    break
                } catch (e: IOException) {
                    if (attempt >= 2) throw e
                    attempt++
                    Thread.sleep(delayMs * attempt)
                }
            }
            Thread.sleep(delayMs)
            offset = end
        }
        return true
    }

    fun disconnectToDevice(): Boolean {
        closeQuietly(connectingSocket)
        closeConnection()
        printBuffer.reset()
        return true
    }

    fun isConnected(): Boolean {
        val socket = _socket ?: return false
        if (!socket.isConnected) return false

        return try {
            socket.outputStream.write(byteArrayOf(0x00))
            socket.outputStream.flush()
            true
        } catch (e: IOException) {
            throw e
        }
    }

    // Encodes the image to ESC/POS bytes and appends them to printBuffer.
    // No socket IO happens here — everything is sent as one continuous stream
    // by commitPrint(), together with any preceding and following text.
    fun printImage(data: ByteArray, align: Int): Boolean {
        var bmp = BitmapFactory.decodeByteArray(data, 0, data.size)

        if (bmp != null) {
            bmp = Utils.scaleBitmapToWidth(bmp, paperWidth)

            val command: ByteArray = Utils.decodeBitmap(bmp) ?: return false

            val alignBytes = when (align) {
                0 -> byteArrayOf(0x1B, 0x61, 0x00)
                1 -> byteArrayOf(0x1B, 0x61, 0x01)
                2 -> byteArrayOf(0x1B, 0x61, 0x02)
                else -> byteArrayOf()
            }
            printBuffer.write(alignBytes)
            printBuffer.write(command)
            // Paper feed for tear-off
            printBuffer.write(byteArrayOf(0x0A, 0x0A, 0x0A, 0x0A))
            // Reset printer to text mode so subsequent text commands work correctly
            printBuffer.write(byteArrayOf(0x1B, 0x40))
            // O `ESC @` inicializa a impressora, e isso zera também o
            // aquecimento do `ESC 7`. Sem repor aqui, um documento fatiado
            // imprime a primeira fatia na densidade pedida e todas as outras
            // na de fábrica — o papel sai mais fraco da emenda para baixo.
            writeHeating()
            return true
        } else {
            Log.e("Print Photo error", "The file doesn't exist")
            return false
        }
    }
}
